/**
 * 时间工具。后端的开放时间判断固定使用 Asia/Shanghai（无夏令时，UTC+8），
 * 这里用固定偏移量而不是浏览器时区，保证身处任何时区的人看到的时段都和服务端一致。
 */
export const HOUR = 3600
export const DAY = 86400
export const TZ_OFFSET = 8 * HOUR

export interface Parts {
  y: number
  m: number
  d: number
  hh: number
  mm: number
  ss: number
  /** 0=周日 */
  dow: number
}

// Howard Hinnant 的 civil_from_days
function civilFromDays(z: number) {
  z += 719468
  const era = Math.floor(z / 146097)
  const doe = z - era * 146097
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365)
  const y = yoe + era * 400
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100))
  const mp = Math.floor((5 * doy + 2) / 153)
  const d = doy - Math.floor((153 * mp + 2) / 5) + 1
  const m = mp < 10 ? mp + 3 : mp - 9
  return { y: m <= 2 ? y + 1 : y, m, d }
}

function daysFromCivil(y: number, m: number, d: number) {
  y -= m <= 2 ? 1 : 0
  const era = Math.floor(y / 400)
  const yoe = y - era * 400
  const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy
  return era * 146097 + doe - 719468
}

export function parts(ts: number): Parts {
  const local = ts + TZ_OFFSET
  const days = Math.floor(local / DAY)
  const sod = local - days * DAY
  const { y, m, d } = civilFromDays(days)
  return {
    y,
    m,
    d,
    hh: Math.floor(sod / HOUR),
    mm: Math.floor((sod % HOUR) / 60),
    ss: sod % 60,
    dow: (((days + 4) % 7) + 7) % 7
  }
}

/** 上海时区某天 hh 点对应的 Unix 秒 */
export function fromCivil(y: number, m: number, d: number, hh = 0): number {
  return daysFromCivil(y, m, d) * DAY + hh * HOUR - TZ_OFFSET
}

/** 当天 00:00（上海） */
export function dayStart(ts: number): number {
  return Math.floor((ts + TZ_OFFSET) / DAY) * DAY - TZ_OFFSET
}

export const floorToHour = (ts: number) => Math.floor(ts / HOUR) * HOUR
export const ceilToHour = (ts: number) => Math.ceil(ts / HOUR) * HOUR

const pad = (n: number) => String(n).padStart(2, '0')
const WEEK = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

export const fmtHM = (ts: number) => {
  const p = parts(ts)
  return `${pad(p.hh)}:${pad(p.mm)}`
}
export const fmtHMS = (ts: number) => `${fmtHM(ts)}:${pad(parts(ts).ss)}`
export const fmtMD = (ts: number) => {
  const p = parts(ts)
  return `${p.m}/${p.d}`
}
export const fmtYMD = (ts: number) => {
  const p = parts(ts)
  return `${p.y}-${pad(p.m)}-${pad(p.d)}`
}
export const weekdayOf = (ts: number) => WEEK[parts(ts).dow]
export const fmtDateTime = (ts: number) => `${fmtYMD(ts)} ${fmtHM(ts)}`

/** 今天 / 明天 / 昨天 / 周X */
export function dayLabel(ts: number, now: number): string {
  const diff = Math.round((dayStart(ts) - dayStart(now)) / DAY)
  if (diff === 0) return '今天'
  if (diff === 1) return '明天'
  if (diff === -1) return '昨天'
  return weekdayOf(ts)
}

/** 14:00–15:00 */
export const fmtSlot = (slot: number) => `${fmtHM(slot)}–${fmtHM(slot + HOUR)}`

/** 今天 14:00–15:00 / 12/20 周日 14:00–15:00 */
export function fmtSlotFull(slot: number, now: number): string {
  const diff = Math.abs(Math.round((dayStart(slot) - dayStart(now)) / DAY))
  const day = diff <= 1 ? dayLabel(slot, now) : `${fmtMD(slot)} ${weekdayOf(slot)}`
  return `${day} ${fmtSlot(slot)}`
}

/** 把连续的整点时段合并成区间文本：14:00–17:00 */
export function fmtSlotRuns(slots: number[]): string {
  const s = [...slots].sort((a, b) => a - b)
  const runs: string[] = []
  let start = 0
  for (let i = 1; i <= s.length; i++) {
    if (i === s.length || s[i] !== s[i - 1] + HOUR) {
      runs.push(`${fmtHM(s[start])}–${fmtHM(s[i - 1] + HOUR)}`)
      start = i
    }
  }
  return runs.join('、')
}

/** 秒数 → 01:05:09 / 05:09 */
export function fmtCountdown(sec: number): string {
  const s = Math.max(0, Math.floor(sec))
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  return h > 0 ? `${h}:${pad(m)}:${pad(s % 60)}` : `${pad(m)}:${pad(s % 60)}`
}

/** 秒数 → 1 小时 05 分 / 12 分钟 */
export function fmtDuration(sec: number): string {
  const m = Math.round(sec / 60)
  if (m < 60) return `${m} 分钟`
  const h = Math.floor(m / 60)
  const r = m % 60
  return r ? `${h} 小时 ${pad(r)} 分` : `${h} 小时`
}
