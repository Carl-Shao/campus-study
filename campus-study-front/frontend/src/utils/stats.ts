import type { Report, RoomCell, Violation } from '@/api/types'

/**
 * 统计报表在前端的聚合模型。
 * 后端 /admin/statistics 一次返回“座位×时段”全部明细（含完整 Seat 对象），体积很大，
 * 这里一次性归约成几张小表后丢弃原始数组，避免页面长期持有几十 MB 的对象。
 */

export interface Acc {
  o: number
  c: number
}
export const rateOf = (a: Acc | undefined) => (a && a.c > 0 ? a.o / a.c : 0)

export interface RoomAgg extends Acc {
  key: string
  building: string
  floorName: string
  room: string
  perSlot: Map<number, Acc>
}

export interface StatsModel {
  from: number
  to: number
  slots: number[]
  total: Acc
  bySlot: Map<number, Acc>
  byBuildingSlot: Map<string, Map<number, Acc>>
  byBuilding: Map<string, Acc>
  rooms: RoomAgg[]
  /** seatId → 窗口内累计 */
  seats: Map<number, Acc>
  violations: Violation[]
}

const add = (m: Map<number, Acc>, k: number, o: number, c: number) => {
  const a = m.get(k)
  if (a) {
    a.o += o
    a.c += c
  } else m.set(k, { o, c })
}

/** 判断某房间在某时段是否开放；后端统计不区分开放时间，前端据此把闭馆时段排除在分母之外 */
export type OpenPredicate = (room: { building: string; floorName: string; room: string }, slot: number) => boolean

export function buildStats(report: Report, from: number, to: number, isOpen?: OpenPredicate): StatsModel {
  const slots: number[] = []
  for (let s = from; s < to; s += 3600) slots.push(s)

  const bySlot = new Map<number, Acc>()
  const byBuildingSlot = new Map<string, Map<number, Acc>>()
  const byBuilding = new Map<string, Acc>()
  const roomMap = new Map<string, RoomAgg>()
  const total: Acc = { o: 0, c: 0 }

  for (const r of report.rooms as RoomCell[]) {
    if (isOpen && !isOpen(r.room, r.slot)) continue
    const o = r.occupiedSeconds
    const c = r.capacitySeconds
    total.o += o
    total.c += c
    add(bySlot, r.slot, o, c)
    const b = r.room.building
    let bs = byBuildingSlot.get(b)
    if (!bs) byBuildingSlot.set(b, (bs = new Map()))
    add(bs, r.slot, o, c)
    const bt = byBuilding.get(b) ?? { o: 0, c: 0 }
    bt.o += o
    bt.c += c
    byBuilding.set(b, bt)
    const key = `${b}|${r.room.floorName}|${r.room.room}`
    let ra = roomMap.get(key)
    if (!ra) roomMap.set(key, (ra = { key, building: b, floorName: r.room.floorName, room: r.room.room, o: 0, c: 0, perSlot: new Map() }))
    ra.o += o
    ra.c += c
    ra.perSlot.set(r.slot, { o, c })
  }

  const seats = new Map<number, Acc>()
  for (const cell of report.heatmap) {
    if (isOpen && !isOpen(cell.seat, cell.slot)) continue
    const a = seats.get(cell.seat.id)
    if (a) {
      a.o += cell.occupiedSeconds
      a.c += cell.capacitySeconds
    } else seats.set(cell.seat.id, { o: cell.occupiedSeconds, c: cell.capacitySeconds })
  }

  return {
    from,
    to,
    slots,
    total,
    bySlot,
    byBuildingSlot,
    byBuilding,
    rooms: [...roomMap.values()],
    seats,
    violations: report.violations
  }
}

/** 使用率最高的时段 */
export function peakSlot(m: StatsModel): { slot: number; rate: number } | null {
  let best: { slot: number; rate: number } | null = null
  for (const [slot, a] of m.bySlot) {
    if (a.c <= 0) continue
    const r = a.o / a.c
    if (!best || r > best.rate) best = { slot, rate: r }
  }
  return best
}

export const pct = (r: number, digits = 0) => `${(r * 100).toFixed(digits)}%`
