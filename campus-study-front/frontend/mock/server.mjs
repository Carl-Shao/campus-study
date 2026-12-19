/**
 * 本地模拟网关：不依赖 Docker / MySQL / Redis，按真实后端的接口、状态码、错误码和业务规则实现，
 * 用于没有启动后端时开发和演示前端。种子座位取自 seat 服务的 schema.sql（1126 个座位）。
 *
 *   npm run mock          # 监听 8080（与网关一致），再另开终端 npm run dev
 *   管理员  admin / Admin12345      学生  student01 / Passw0rd!
 */
import http from 'node:http'
import crypto from 'node:crypto'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const seed = JSON.parse(readFileSync(fileURLToPath(new URL('./seed.json', import.meta.url)), 'utf8'))
const PORT = Number(process.env.PORT || 8080)
const SECRET = crypto.randomBytes(32)
const HOUR = 3600
const GRACE = 900
// MOCK_OFFSET_HOURS：把模拟服务器的“当前时间”整体拨快，便于在夜里调试开放时段内的流程
const OFFSET = Number(process.env.MOCK_OFFSET_HOURS || 0) * 3600
const nowS = () => Math.floor(Date.now() / 1000) + OFFSET

/* ───────── 数据 ───────── */
const seats = seed.seats.map((s) => ({ ...s }))
const seatById = new Map(seats.map((s) => [s.id, s]))
const users = []
const bookings = []
const claims = new Map() // booking id -> {seatId,userId,slot}
const notices = []
const revoked = new Set()
const events = new Map() // userId -> [{key,slot,bookingId,kind}]
let nextUser = 1
let nextBooking = 1

function addUser(username, password, role = 'STUDENT') {
  const u = { id: nextUser++, username, password, role, credit: 100, blocked: false, consecutiveNoShows: 0 }
  users.push(u)
  return u
}
const view = (u) => ({ id: u.id, username: u.username, role: u.role, credit: u.credit, blocked: u.blocked, consecutiveNoShows: u.consecutiveNoShows })
addUser('admin', process.env.ADMIN_PASSWORD || 'Admin12345', 'ADMIN')
for (let i = 1; i <= 300; i++) addUser(`student${String(i).padStart(2, '0')}`, 'Passw0rd!')

/* ───────── 业务规则（与后端 Reservation / CreditPolicy 一致） ───────── */
const err = (status, errno, errmsg) => Object.assign(new Error(errmsg), { status, errno })
const E = {
  UNAUTH: () => err(401, 40001, '请重新登录'),
  FORBIDDEN: () => err(403, 40003, '无权执行此操作'),
  NOT_FOUND: () => err(404, 40004, '资源不存在'),
  BAD: (m = '参数错误') => err(400, 40000, m)
}

function claimOf(b) {
  claims.set(b.id, { seatId: b.seatId, userId: b.userId, slot: b.slot })
}
function releaseIfDone(b) {
  if (['CANCELLED', 'EXPIRED', 'COMPLETED'].includes(b.state)) claims.delete(b.id)
}
function notify(userId, kind, message, key) {
  const eventKey = key ?? crypto.randomUUID()
  if (notices.some((n) => n.eventKey === eventKey)) return
  notices.unshift({ eventKey, userId, kind, message })
}

function applyCredit(u, ev) {
  const list = events.get(u.id) ?? []
  if (list.some((e) => e.key === ev.key)) return
  const all = [...list, ev].sort((a, b) => (a.slot ?? -1) - (b.slot ?? -1) || (a.bookingId ?? -1) - (b.bookingId ?? -1) || a.key.localeCompare(b.key))
  let credit = 100
  let streak = 0
  let policyBlocked = false
  for (const e of all) {
    if (e.kind === 'CHECK_IN') streak = 0
    else {
      streak += 1
      credit = Math.max(0, credit - (streak === 1 ? 10 : streak === 2 ? 15 : 20))
      policyBlocked = policyBlocked || credit < 60
    }
  }
  events.set(u.id, all)
  const was = u.blocked
  u.credit = credit
  u.consecutiveNoShows = streak
  u.blocked = u.blocked || (ev.kind === 'NO_SHOW' && credit < 60)
  if (!was && u.blocked) notify(u.id, 'BLACKLIST', '账号已列入黑名单')
}

function expireDue() {
  const t = nowS()
  for (const b of bookings) {
    if (b.state === 'RESERVED' && b.deadline <= t) {
      b.state = 'EXPIRED'
      releaseIfDone(b)
      notify(b.userId, 'EXPIRED', `超时未签到，座位已释放 #${b.id}`, `booking-${b.id}-EXPIRED`)
      const u = users.find((x) => x.id === b.userId)
      if (u) applyCredit(u, { key: `booking-${b.id}-PENALTY`, slot: b.slot, bookingId: b.id, kind: 'NO_SHOW' })
    }
  }
}
setInterval(expireDue, 2000)

function create(user, seatId, slot) {
  const seat = seatById.get(seatId)
  if (!seat) throw err(404, 43001, '座位不存在')
  const t = nowS()
  if (slot % HOUR !== 0 || slot <= t - HOUR || slot > t + 7 * 24 * HOUR) throw err(400, 41001, '请选择七天内尚未结束的整点时段')
  if (!seat.roomEnabled || seat.status === 'MAINTENANCE') throw err(409, 43002, '座位已停用')
  if (user.blocked) throw err(403, 41004, '账号已列入黑名单')
  if (!openAt(seat, slot)) throw err(403, 43003, '不在自习室开放时间')
  for (const c of claims.values())
    if (c.slot === slot && (c.seatId === seatId || c.userId === user.id)) throw err(409, 41005, `座位 ${seatId} 或该学生在此时段已有预约`)
  const b = { id: nextBooking++, userId: user.id, seatId, slot, state: 'RESERVED', checkedAt: null, leftAt: null, deadline: Math.min(slot + HOUR, Math.max(slot, t) + GRACE) }
  bookings.push(b)
  claimOf(b)
  notify(user.id, 'RESERVED', `预约成功 #${b.id}`, `booking-${b.id}-RESERVED`)
  return b
}
function secs(v) {
  const [h, m = 0, s = 0] = String(v).split(':').map(Number)
  return h * 3600 + m * 60 + s
}
function openAt(seat, slot) {
  const open = secs(seat.openTime)
  const close = secs(seat.closeTime)
  const d0 = Math.floor((slot + 8 * HOUR) / 86400) * 86400 - 8 * HOUR
  return [d0, d0 - 86400].some((day) => slot >= day + open && slot + HOUR <= day + (close < open ? 86400 + close : close))
}
const own = (id, user) => {
  const b = bookings.find((x) => x.id === id)
  if (!b || b.userId !== user.id) throw E.NOT_FOUND()
  return b
}

/* ───────── 种子：历史使用记录 + 当前占用，让统计页和地图有内容 ───────── */
;(function seedBookings() {
  const t = nowS()
  const open = (slot, s) => openAt(s, slot)
  let r = 7
  const rand = () => ((r = (r * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff)
  // student01~03 保持干净（无历史记录），方便演示正常账号的流程
  const students = users.filter((u) => u.role === 'STUDENT' && u.id > 4)
  const first = Math.floor(t / HOUR) * HOUR - 36 * HOUR
  for (let slot = first; slot < first + 36 * HOUR + 10 * HOUR; slot += HOUR) {
    const target = open(slot, seats[0]) ? Math.round(seats.length * (0.1 + 0.35 * rand())) : 0
    const used = new Set()
    for (let i = 0; i < target; i++) {
      const s = seats[Math.floor(rand() * seats.length)]
      const u = students[Math.floor(rand() * students.length)]
      if (s.status === 'MAINTENANCE' || used.has('s' + s.id) || used.has('u' + u.id)) continue
      used.add('s' + s.id)
      used.add('u' + u.id)
      const b = { id: nextBooking++, userId: u.id, seatId: s.id, slot, state: 'RESERVED', checkedAt: null, leftAt: null, deadline: slot + GRACE }
      const past = slot + HOUR <= t
      if (past) {
        const x = rand()
        if (x < 0.78) {
          b.state = 'COMPLETED'
          b.checkedAt = slot + Math.floor(rand() * 600)
          b.leftAt = Math.min(slot + HOUR, b.checkedAt + 1200 + Math.floor(rand() * 2400))
        } else if (x < 0.9) b.state = 'EXPIRED'
        else b.state = 'CANCELLED'
      } else if (slot <= t) {
        b.state = 'CHECKED_IN'
        b.checkedAt = slot + 120
        b.deadline = slot + GRACE
      }
      bookings.push(b)
      if (b.state === 'RESERVED' || b.state === 'CHECKED_IN') claimOf(b)
    }
  }
  for (const b of bookings.filter((x) => x.state === 'EXPIRED')) {
    const u = users.find((x) => x.id === b.userId)
    applyCredit(u, { key: `booking-${b.id}-PENALTY`, slot: b.slot, bookingId: b.id, kind: 'NO_SHOW' })
  }
  notices.length = 0
})()

/* ───────── 统计（与 StatisticsService 一致） ───────── */
function usageHour(checkedAt, leftAt, slot, now) {
  const end = Math.max(slot, Math.min(now, slot + HOUR))
  if (checkedAt == null) return [0, end - slot]
  const start = Math.max(checkedAt, slot)
  const stop = leftAt == null ? end : Math.min(end, leftAt)
  return [Math.max(0, stop - start), end - slot]
}
function report(from, to) {
  if (from < 0 || from % HOUR || to % HOUR || to <= from || to - from > 7 * 24 * HOUR) throw err(400, 40000, '查询区间须为整点，最多七天')
  const now = nowS()
  const usage = new Map()
  const viol = new Map()
  for (const b of bookings) {
    if (b.slot < from || b.slot >= to) continue
    if (b.checkedAt != null) {
      const [o, c] = usageHour(b.checkedAt, b.leftAt, b.slot, now)
      const k = `${b.slot}:${b.seatId}`
      usage.set(k, [(usage.get(k)?.[0] ?? 0) + o, c])
    }
    if (b.state === 'EXPIRED') viol.set(b.userId, (viol.get(b.userId) ?? 0) + 1)
  }
  const heatmap = []
  const rooms = []
  for (let slot = from; slot < to; slot += HOUR) {
    const sums = new Map()
    for (const s of seats) {
      let u
      if (!s.roomEnabled || s.status === 'MAINTENANCE') u = [0, 0]
      else u = usage.get(`${slot}:${s.id}`) ?? usageHour(null, null, slot, now)
      heatmap.push({ slot, seat: s, occupiedSeconds: u[0], capacitySeconds: u[1], rate: u[1] ? u[0] / u[1] : 0 })
      const key = `${s.campus}|${s.building}|${s.floorName}|${s.room}`
      const cur = sums.get(key) ?? { room: { campus: s.campus, building: s.building, floorName: s.floorName, room: s.room }, o: 0, c: 0 }
      cur.o += u[0]
      cur.c += u[1]
      sums.set(key, cur)
    }
    for (const v of sums.values()) rooms.push({ slot, room: v.room, occupiedSeconds: v.o, capacitySeconds: v.c, rate: v.c ? v.o / v.c : 0 })
  }
  const violations = [...viol.entries()]
    .map(([userId, count]) => ({ userId, username: users.find((u) => u.id === userId)?.username ?? null, count }))
    .sort((a, b) => b.count - a.count || a.userId - b.userId)
  return { heatmap, rooms, violations }
}

/* ───────── JWT ───────── */
const b64 = (o) => Buffer.from(typeof o === 'string' ? o : JSON.stringify(o)).toString('base64url')
function issue(u) {
  const t = nowS()
  const head = b64({ alg: 'HS256', typ: 'JWT' })
  const body = b64({ iss: 'campus-user', aud: 'campus-api', jti: crypto.randomUUID(), sub: String(u.id), role: u.role, iat: t, exp: t + 86400 })
  const sig = crypto.createHmac('sha256', SECRET).update(`${head}.${body}`).digest('base64url')
  return `${head}.${body}.${sig}`
}
function identity(req) {
  const h = req.headers.authorization
  if (!h?.startsWith('Bearer ')) throw E.UNAUTH()
  const [head, body, sig] = h.slice(7).split('.')
  if (!sig || crypto.createHmac('sha256', SECRET).update(`${head}.${body}`).digest('base64url') !== sig) throw E.UNAUTH()
  const p = JSON.parse(Buffer.from(body, 'base64url').toString())
  if (p.exp <= nowS() || revoked.has(p.jti)) throw E.UNAUTH()
  const user = users.find((u) => u.id === Number(p.sub))
  if (!user) throw E.UNAUTH()
  return { user, jti: p.jti }
}
const admin = (req) => {
  const { user } = identity(req)
  if (user.role !== 'ADMIN') throw E.FORBIDDEN()
  return user
}
const page = (all, q) => {
  const p = Number(q.get('page') ?? 1)
  const s = Number(q.get('size') ?? 50)
  if (!(p >= 1) || !(s >= 1 && s <= 200)) throw E.BAD('page 从 1 开始，size 为 1～200')
  return { total: all.length, page: p, size: s, items: all.slice((p - 1) * s, p * s) }
}

/* ───────── 路由 ───────── */
async function route(req, url, body) {
  const m = req.method
  const p = url.pathname.replace(/^\/api/, '')
  const q = url.searchParams
  let g

  if (m === 'POST' && p === '/auth/register') {
    const { username, password } = body
    if (username === 'admin') throw err(409, 40004, '用户名已保留')
    if (!/^[A-Za-z0-9_]{3,32}$/.test(username ?? '') || !password || password.length < 8 || Buffer.byteLength(password) > 72) throw E.BAD('检查用户名和密码长度')
    if (users.some((u) => u.username === username)) throw err(409, 40004, '用户名已存在')
    addUser(username, password)
    return null
  }
  if (m === 'POST' && p === '/auth/login') {
    const u = users.find((x) => x.username === body.username)
    if (!u || u.password !== body.password) throw E.UNAUTH()
    return { token: issue(u) }
  }
  if (m === 'POST' && p === '/auth/logout') {
    const { jti } = identity(req)
    revoked.add(jti)
    return null
  }
  if (m === 'GET' && p === '/users/me') return view(identity(req).user)

  if (m === 'GET' && p === '/admin/users') {
    admin(req)
    return page(users.map(view), q)
  }
  if ((g = p.match(/^\/admin\/users\/(\d+)\/blacklist$/)) && m === 'PUT') {
    admin(req)
    const u = users.find((x) => x.id === Number(g[1]))
    if (!u) throw err(404, 40004, '用户不存在')
    const blocked = q.get('blocked') === 'true'
    if (!u.blocked && blocked) notify(u.id, 'BLACKLIST', '账号已列入黑名单')
    u.blocked = blocked
    return null
  }

  if (m === 'GET' && p === '/seats') {
    identity(req)
    return seats
  }
  if ((g = p.match(/^\/admin\/seats\/(\d+)\/maintenance$/)) && m === 'PUT') {
    admin(req)
    const s = seatById.get(Number(g[1]))
    if (!s) throw err(404, 43001, '座位不存在')
    if (typeof body.enabled !== 'boolean' || (body.reason && body.reason.length > 255)) throw E.BAD()
    if (body.enabled) {
      s.status = 'MAINTENANCE'
      s.statusReason = body.reason ?? null
    } else if (s.status === 'MAINTENANCE') {
      s.status = 'FREE'
      s.statusReason = null
    }
    return null
  }

  if (m === 'POST' && p === '/reservations') {
    const { user } = identity(req)
    return create(user, body.seatId, body.slot)
  }
  if (m === 'GET' && p === '/reservations') {
    const { user } = identity(req)
    return page(bookings.filter((b) => b.userId === user.id).sort((a, b) => b.id - a.id), q)
  }
  if (m === 'GET' && p === '/reservations/occupancy') {
    identity(req)
    const slot = Number(q.get('slot'))
    if (slot % HOUR) throw err(400, 41001, '请选择七天内尚未结束的整点时段')
    return [...claims.values()].filter((c) => c.slot === slot).map((c) => c.seatId).sort((a, b) => a - b)
  }
  if ((g = p.match(/^\/reservations\/(\d+)\/(check-in|cancel|leave|check-out)$/)) && m === 'POST') {
    const { user } = identity(req)
    const b = own(Number(g[1]), user)
    const t = nowS()
    if (g[2] === 'check-in') {
      if (b.state !== 'RESERVED' || t < b.slot || t >= b.deadline) throw err(409, 41002, '当前状态或时间不允许签到')
      b.state = 'CHECKED_IN'
      b.checkedAt = t
      setTimeout(() => applyCredit(user, { key: `booking-${b.id}-CHECK_IN`, slot: b.slot, bookingId: b.id, kind: 'CHECK_IN' }), 3000)
    } else if (g[2] === 'cancel') {
      if (b.state !== 'RESERVED' || t >= b.deadline) throw err(409, 41003, '预约不能取消')
      b.state = 'CANCELLED'
    } else if (b.state !== 'COMPLETED') {
      if (b.state !== 'CHECKED_IN') throw err(409, 41006, '当前状态不允许离座')
      b.state = 'COMPLETED'
      b.leftAt = t
    }
    releaseIfDone(b)
    return b
  }

  if (m === 'GET' && p === '/notifications') {
    const { user } = identity(req)
    return notices.filter((n) => n.userId === user.id)
  }

  if (m === 'GET' && p === '/admin/statistics') {
    admin(req)
    return report(Number(q.get('from')), Number(q.get('to')))
  }
  if (m === 'GET' && p === '/admin/statistics/heatmap') {
    admin(req)
    return page(report(Number(q.get('from')), Number(q.get('to'))).heatmap, q)
  }
  throw E.NOT_FOUND()
}

http
  .createServer((req, res) => {
    const url = new URL(req.url, 'http://x')
    let raw = ''
    req.on('data', (c) => (raw += c))
    req.on('end', async () => {
      const send = (status, obj) => {
        res.writeHead(status, { 'Content-Type': 'application/json;charset=UTF-8', Date: new Date(Date.now() + OFFSET * 1000).toUTCString() })
        res.end(JSON.stringify(obj))
      }
      try {
        const data = await route(req, url, raw ? JSON.parse(raw) : {})
        send(200, { errno: 0, errmsg: '成功', data })
      } catch (e) {
        if (e.errno) send(e.status, { errno: e.errno, errmsg: e.message, data: null })
        else {
          console.error(e)
          send(500, { errno: 50000, errmsg: '服务暂时不可用', data: null })
        }
      }
    })
  })
  .listen(PORT, () => console.log(`mock gateway on http://localhost:${PORT}  (admin/Admin12345, student01/Passw0rd!)`))
