import type { Seat } from '@/api/types'
import { DAY, HOUR, dayStart } from './time'

/**
 * 对应后端 core 的 HourSlots 与 reservation 的 CampusBookingPolicy。
 * 前端复刻只用于“提前置灰不可选的时段”，最终是否允许预约永远以服务端为准。
 */

export const ADVANCE_SECONDS = 7 * DAY

export const aligned = (ts: number) => ts % HOUR === 0
export const slotEnd = (slot: number) => slot + HOUR
export const slotEnded = (slot: number, now: number) => slot <= now - HOUR
export const bookable = (slot: number, now: number) =>
  aligned(slot) && !slotEnded(slot, now) && slot <= now + ADVANCE_SECONDS

/** 当前整点起到七天后的全部整点时段 */
export function nextSevenDays(now: number): number[] {
  const first = Math.floor(now / HOUR) * HOUR
  const out: number[] = []
  for (let s = first; s <= now + ADVANCE_SECONDS; s += HOUR) out.push(s)
  return out
}

/** "07:00:00" 或 [7,0] → 当天秒数 */
export function clockSeconds(v: string | number[] | null | undefined): number | null {
  if (v == null) return null
  if (Array.isArray(v)) return (v[0] ?? 0) * 3600 + (v[1] ?? 0) * 60 + (v[2] ?? 0)
  const m = /^(\d{1,2}):(\d{2})(?::(\d{2}))?/.exec(v)
  if (!m) return null
  return Number(m[1]) * 3600 + Number(m[2]) * 60 + Number(m[3] ?? 0)
}

export function clockLabel(v: string | number[] | null | undefined): string {
  const s = clockSeconds(v)
  if (s == null) return '--:--'
  return `${String(Math.floor(s / 3600)).padStart(2, '0')}:${String(Math.floor((s % 3600) / 60)).padStart(2, '0')}`
}

type Hours = Pick<Seat, 'openTime' | 'closeTime'>

/** 该时段是否整段落在房间开放时间内（支持跨午夜，如 22:00–02:00） */
export function isOpenAt(room: Hours, slot: number): boolean {
  const open = clockSeconds(room.openTime)
  const close = clockSeconds(room.closeTime)
  if (open == null || close == null) return false
  const d0 = dayStart(slot)
  for (const day of [d0, d0 - DAY]) {
    const opening = day + open
    const closing = day + (close < open ? DAY + close : close)
    if (slot >= opening && slot + HOUR <= closing) return true
  }
  return false
}

export type SeatBlock = 'maintenance' | 'room-disabled' | null

/** 后端策略里与具体时段无关的拒绝条件 */
export function seatBlock(seat: Pick<Seat, 'roomEnabled' | 'status'>): SeatBlock {
  if (!seat.roomEnabled) return 'room-disabled'
  if (seat.status === 'MAINTENANCE') return 'maintenance'
  return null
}
