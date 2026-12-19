import type { Seat } from '@/api/types'

/**
 * 把后端 /api/seats 返回的扁平座位列表还原成「楼栋 → 楼层 → 自习室 → 桌子/座位」的几何模型。
 *
 * 后端只提供座位坐标 (posX, posY)、朝向 rotation、桌组编号 lineNo，没有墙体和桌子的数据。
 * 这里完全从座位反推（座位朝向指向桌子，同一 lineNo 是一排），因此以后新增楼栋或调整座位坐标，
 * 前端无需改代码就能画出来。
 */

export interface Rect {
  x0: number
  z0: number
  x1: number
  z1: number
}

export interface Desk {
  shape: 'rect' | 'round'
  x: number
  z: number
  /** 矩形桌：长（沿 angle 方向）、宽 */
  w: number
  d: number
  /** 圆桌半径 */
  r: number
  /** 长边方向角（弧度，x 轴为 0） */
  angle: number
  power: boolean
}

export type RoomLayout = 'long' | 'round' | 'single' | 'classroom' | 'group' | 'mixed'

export const LAYOUT_LABEL: Record<RoomLayout, string> = {
  long: '长桌',
  round: '圆桌',
  single: '单人隔间',
  classroom: '课桌 · 面向讲台',
  group: '小组桌',
  mixed: '长桌 + 圆桌'
}

export interface RoomModel {
  id: number
  room: string
  building: string
  floorName: string
  level: number
  index: number
  seats: Seat[]
  rect: Rect
  cx: number
  cz: number
  door: { x: number; z: number; side: 'n' | 's' }
  desks: Desk[]
  board: { x: number; z: number; w: number; d: number; vertical: boolean } | null
  layout: RoomLayout
  powerSeats: number
  enabled: boolean
  openTime: Seat['openTime']
  closeTime: Seat['closeTime']
  accent: string
  rug: string
}

export interface FloorModel {
  name: string
  level: number
  rooms: RoomModel[]
  seats: Seat[]
}

export interface BuildingModel {
  name: string
  campus: string
  floors: FloorModel[]
  rooms: RoomModel[]
  seats: Seat[]
  /** 整栋楼的统一边界（所有楼层共用，切换楼层时画面不会跳） */
  bounds: Rect
  /** 几何指纹：座位状态变化时不变，坐标/数量变化时才变，用来决定是否重建 3D 场景 */
  geomKey: string
}

const ACCENTS = ['#b3905a', '#6d9fd8', '#9a7fd1', '#7d8a99']
const RUGS = ['#f3ead3', '#e3edf5', '#ece6f4', '#e6efe9']

/* ─────────────── 小工具 ─────────────── */

export const rectW = (r: Rect) => r.x1 - r.x0
export const rectD = (r: Rect) => r.z1 - r.z0

function union(a: Rect, b: Rect): Rect {
  return { x0: Math.min(a.x0, b.x0), z0: Math.min(a.z0, b.z0), x1: Math.max(a.x1, b.x1), z1: Math.max(a.z1, b.z1) }
}

function bboxOf(seats: Seat[]): Rect {
  let x0 = Infinity,
    z0 = Infinity,
    x1 = -Infinity,
    z1 = -Infinity
  for (const s of seats) {
    x0 = Math.min(x0, s.posX)
    x1 = Math.max(x1, s.posX)
    z0 = Math.min(z0, s.posY)
    z1 = Math.max(z1, s.posY)
  }
  return { x0, z0, x1, z1 }
}

const pad = (r: Rect, p: number): Rect => ({ x0: r.x0 - p, z0: r.z0 - p, x1: r.x1 + p, z1: r.z1 + p })

function hash(str: string): string {
  let h = 5381
  for (let i = 0; i < str.length; i++) h = ((h << 5) + h + str.charCodeAt(i)) | 0
  return (h >>> 0).toString(16)
}

/** 一维聚类：排序后相邻差超过 gap 就分成新的一簇，返回每个 key 所在簇的均值 */
export function clusterAnchors(items: { key: number; v: number }[], gap = 5): Map<number, number> {
  const sorted = [...items].sort((a, b) => a.v - b.v)
  const out = new Map<number, number>()
  let group: typeof sorted = []
  const flush = () => {
    if (!group.length) return
    const mean = group.reduce((s, g) => s + g.v, 0) / group.length
    for (const g of group) out.set(g.key, mean)
    group = []
  }
  for (const it of sorted) {
    if (group.length && it.v - group[group.length - 1].v > gap) flush()
    group.push(it)
  }
  flush()
  return out
}

/* ─────────────── 桌子反推 ─────────────── */

interface Line {
  no: number
  seats: Seat[]
  c: { x: number; z: number }
  f: { x: number; z: number }
  axis: { x: number; z: number }
  ext: number
  pitch: number
  ring: boolean
  ringR: number
}

function analyseLine(no: number, seats: Seat[]): Line {
  const n = seats.length
  let cx = 0,
    cz = 0,
    fx = 0,
    fz = 0
  for (const s of seats) {
    cx += s.posX
    cz += s.posY
    fx += Math.sin(s.rotation)
    fz += Math.cos(s.rotation)
  }
  cx /= n
  cz /= n
  const flen = Math.hypot(fx, fz) / n
  const ring = n >= 3 && flen < 0.45
  if (ring) {
    const ringR = seats.reduce((m, s) => m + Math.hypot(s.posX - cx, s.posY - cz), 0) / n
    return { no, seats, c: { x: cx, z: cz }, f: { x: 0, z: 1 }, axis: { x: 1, z: 0 }, ext: 0, pitch: 1, ring, ringR }
  }
  const f = flen > 0 ? { x: fx / (flen * n), z: fz / (flen * n) } : { x: 0, z: 1 }
  const axis = { x: -f.z, z: f.x }
  const proj = seats.map((s) => (s.posX - cx) * axis.x + (s.posY - cz) * axis.z).sort((a, b) => a - b)
  let pitch = Infinity
  for (let i = 1; i < proj.length; i++) {
    const g = proj[i] - proj[i - 1]
    if (g > 0.2) pitch = Math.min(pitch, g)
  }
  if (!Number.isFinite(pitch)) pitch = 1.2
  return { no, seats, c: { x: cx, z: cz }, f, axis, ext: proj[n - 1] - proj[0], pitch, ring: false, ringR: 0 }
}

const linePower = (l: Line) => l.seats.some((s) => s.type === 'POWER' || s.type === 'WINDOW_POWER')

export function deriveDesks(seats: Seat[]): { desks: Desk[]; layout: RoomLayout } {
  const byLine = new Map<number, Seat[]>()
  for (const s of seats) {
    const arr = byLine.get(s.lineNo)
    if (arr) arr.push(s)
    else byLine.set(s.lineNo, [s])
  }
  const lines = [...byLine.entries()].sort((a, b) => a[0] - b[0]).map(([no, ss]) => analyseLine(no, ss))
  const desks: Desk[] = []
  const used = new Set<number>()
  let ring = 0,
    longPair = 0,
    groupPair = 0,
    carrel = 0,
    classroom = 0

  for (const l of lines) {
    if (!l.ring) continue
    ring++
    desks.push({ shape: 'round', x: l.c.x, z: l.c.z, w: 0, d: 0, r: l.ringR * 0.56, angle: 0, power: linePower(l) })
  }

  const dir = lines.filter((l) => !l.ring)
  for (const a of dir) {
    if (used.has(a.no)) continue
    let best: { b: Line; sep: number } | null = null
    for (const b of dir) {
      if (b === a || used.has(b.no)) continue
      if (a.f.x * b.f.x + a.f.z * b.f.z > -0.9) continue
      const dx = b.c.x - a.c.x
      const dz = b.c.z - a.c.z
      const sepA = dx * a.f.x + dz * a.f.z
      const sepB = -(dx * b.f.x + dz * b.f.z)
      if (sepA < 1.2 || sepA > 3.4 || sepB < 1.2) continue
      const lateral = Math.abs(dx * a.axis.x + dz * a.axis.z)
      if (lateral > Math.max(a.ext, b.ext) / 2 + Math.max(a.pitch, b.pitch)) continue
      if (!best || sepA < best.sep) best = { b, sep: sepA }
    }
    if (best) {
      used.add(a.no)
      used.add(best.b.no)
      const b = best.b
      const ext = Math.max(a.ext, b.ext)
      ext >= 2.4 ? longPair++ : groupPair++
      desks.push({
        shape: 'rect',
        x: (a.c.x + b.c.x) / 2,
        z: (a.c.z + b.c.z) / 2,
        w: ext + Math.max(a.pitch, b.pitch),
        d: Math.max(0.8, best.sep - 0.8),
        r: 0,
        angle: Math.atan2(a.axis.z, a.axis.x),
        power: linePower(a) || linePower(b)
      })
    }
  }
  for (const a of dir) {
    if (used.has(a.no)) continue
    a.seats.length >= 6 ? carrel++ : classroom++
    desks.push({
      shape: 'rect',
      x: a.c.x + a.f.x * 0.95,
      z: a.c.z + a.f.z * 0.95,
      w: a.ext + a.pitch,
      d: 0.7,
      r: 0,
      angle: Math.atan2(a.axis.z, a.axis.x),
      power: linePower(a)
    })
  }

  let layout: RoomLayout = 'classroom'
  if (ring && longPair) layout = 'mixed'
  else if (ring) layout = 'round'
  else if (longPair) layout = 'long'
  else if (carrel) layout = 'single'
  else if (groupPair) layout = 'group'
  else if (classroom) layout = 'classroom'
  return { desks, layout }
}

/* ─────────────── 楼栋模型 ─────────────── */

export function floorLevel(name: string, fallback: number): number {
  const n = parseInt(name, 10)
  return Number.isFinite(n) ? n : fallback
}

export function buildBuildings(all: Seat[]): BuildingModel[] {
  const byBuilding = new Map<string, Seat[]>()
  for (const s of all) {
    const arr = byBuilding.get(s.building)
    if (arr) arr.push(s)
    else byBuilding.set(s.building, [s])
  }

  const out: BuildingModel[] = []
  for (const [name, seats] of byBuilding) {
    // 先按房间聚合
    const byRoom = new Map<number, Seat[]>()
    for (const s of seats) {
      const arr = byRoom.get(s.roomId)
      if (arr) arr.push(s)
      else byRoom.set(s.roomId, [s])
    }
    const boxes = new Map<number, Rect>()
    for (const [id, ss] of byRoom) boxes.set(id, bboxOf(ss))

    // 楼栋级聚类：同一列/同一行的房间在各楼层对齐
    const cx = clusterAnchors([...boxes].map(([key, b]) => ({ key, v: (b.x0 + b.x1) / 2 })))
    const cz = clusterAnchors([...boxes].map(([key, b]) => ({ key, v: (b.z0 + b.z1) / 2 })))
    const P = 1.0
    let W = 0,
      D = 0
    for (const b of boxes.values()) {
      W = Math.max(W, rectW(b) + 2 * P)
      D = Math.max(D, rectD(b) + 2 * P)
    }
    const centres = [...boxes.keys()].map((id) => ({ x: cx.get(id)!, z: cz.get(id)! }))
    const midX = centres.reduce((s, c) => s + c.x, 0) / centres.length
    const midZ = centres.reduce((s, c) => s + c.z, 0) / centres.length

    const floorNames = [...new Set(seats.map((s) => s.floorName))]
    const levelOf = new Map(floorNames.map((f, i) => [f, floorLevel(f, i + 1)]))
    const sortedFloors = floorNames.sort((a, b) => levelOf.get(a)! - levelOf.get(b)!)

    const rooms: RoomModel[] = []
    const floors: FloorModel[] = sortedFloors.map((fname) => {
      const roomIds = [...byRoom.entries()]
        .filter(([, ss]) => ss[0].floorName === fname)
        .map(([id]) => id)
        .sort((a, b) => a - b)
      const floorRooms = roomIds.map((id, index) => {
        const ss = byRoom.get(id)!
        const box = boxes.get(id)!
        const ax = cx.get(id)!
        const az = cz.get(id)!
        const base: Rect = { x0: ax - W / 2, x1: ax + W / 2, z0: az - D / 2, z1: az + D / 2 }
        const rect = union(base, pad(box, 0.9))
        const rcx = (rect.x0 + rect.x1) / 2
        const rcz = (rect.z0 + rect.z1) / 2
        const side: 'n' | 's' = rcz < midZ ? 's' : 'n'
        const shift = Math.max(-1, Math.min(1, (midX - rcx) / (W / 2))) * W * 0.25
        const { desks, layout } = deriveDesks(ss)

        // 课桌式教室：座位朝向一致 → 讲台/黑板在朝向那一侧的墙边
        let board: RoomModel['board'] = null
        if (layout === 'classroom') {
          let fx = 0,
            fz = 0
          for (const s of ss) {
            fx += Math.sin(s.rotation)
            fz += Math.cos(s.rotation)
          }
          const len = Math.hypot(fx, fz) / ss.length
          if (len > 0.8) {
            const vertical = Math.abs(fx) > Math.abs(fz)
            board = vertical
              ? { x: fx > 0 ? rect.x1 - 0.4 : rect.x0 + 0.4, z: rcz, w: Math.min(8, rectD(rect) * 0.65), d: 0.18, vertical }
              : { x: rcx, z: fz > 0 ? rect.z1 - 0.4 : rect.z0 + 0.4, w: Math.min(8, rectW(rect) * 0.65), d: 0.18, vertical }
          }
        }
        const model: RoomModel = {
          id,
          room: ss[0].room,
          building: name,
          floorName: fname,
          level: levelOf.get(fname)!,
          index,
          seats: ss,
          rect,
          cx: rcx,
          cz: rcz,
          door: { x: Math.max(rect.x0 + 1.4, Math.min(rect.x1 - 1.4, rcx + shift)), z: side === 's' ? rect.z1 : rect.z0, side },
          desks,
          board,
          layout,
          powerSeats: ss.filter((s) => s.type === 'POWER' || s.type === 'WINDOW_POWER').length,
          enabled: ss[0].roomEnabled,
          openTime: ss[0].openTime,
          closeTime: ss[0].closeTime,
          accent: ACCENTS[index % ACCENTS.length],
          rug: RUGS[(index + levelOf.get(fname)!) % RUGS.length]
        }
        rooms.push(model)
        return model
      })
      return { name: fname, level: levelOf.get(fname)!, rooms: floorRooms, seats: floorRooms.flatMap((r) => r.seats) }
    })

    let bounds = rooms[0].rect
    for (const r of rooms) bounds = union(bounds, r.rect)
    bounds = pad(bounds, 2.2)

    const geomKey = hash(
      seats
        .map((s) => `${s.id}|${s.posX}|${s.posY}|${s.rotation}|${s.roomId}`)
        .sort()
        .join(';')
    )
    out.push({ name, campus: seats[0].campus, floors, rooms, seats, bounds, geomKey })
  }
  // 以 room_id 最小的座位出现顺序为准（图书馆在前，教学楼在后）
  out.sort((a, b) => Math.min(...a.rooms.map((r) => r.id)) - Math.min(...b.rooms.map((r) => r.id)))
  return out
}
