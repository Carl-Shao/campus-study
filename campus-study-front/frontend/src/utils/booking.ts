import type { Booking, BookingState } from '@/api/types'
import { HOUR } from './time'

/** 与后端 Reservation 领域对象中的状态迁移保持一致，用于决定按钮是否可点以及展示原因 */

export const ACTIVE_STATES: BookingState[] = ['RESERVED', 'CHECKED_IN']
export const isActive = (b: Pick<Booking, 'state'>) => ACTIVE_STATES.includes(b.state)

export const canCheckIn = (b: Booking, now: number) =>
  b.state === 'RESERVED' && now >= b.slot && now < b.deadline
export const canCancel = (b: Booking, now: number) => b.state === 'RESERVED' && now < b.deadline
export const canLeave = (b: Booking) => b.state === 'CHECKED_IN'

export type Phase =
  | 'upcoming' // 已预约，签到窗口未开启
  | 'check-in-open' // 可以签到
  | 'overdue' // 超过签到截止，等待系统释放
  | 'in-use' // 已签到使用中
  | 'completed'
  | 'cancelled'
  | 'expired'

export function phaseOf(b: Booking, now: number): Phase {
  switch (b.state) {
    case 'RESERVED':
      if (now < b.slot) return 'upcoming'
      return now < b.deadline ? 'check-in-open' : 'overdue'
    case 'CHECKED_IN':
      return 'in-use'
    case 'COMPLETED':
      return 'completed'
    case 'CANCELLED':
      return 'cancelled'
    case 'EXPIRED':
      return 'expired'
  }
}

export const STATE_TEXT: Record<BookingState, string> = {
  RESERVED: '已预约',
  CHECKED_IN: '使用中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  EXPIRED: '超时释放'
}

export const PHASE_TEXT: Record<Phase, string> = {
  upcoming: '待签到',
  'check-in-open': '可签到',
  overdue: '签到超时',
  'in-use': '使用中',
  completed: '已完成',
  cancelled: '已取消',
  expired: '超时释放'
}

export type Tone = 'gold' | 'green' | 'blue' | 'orange' | 'red' | 'gray'
export const PHASE_TONE: Record<Phase, Tone> = {
  upcoming: 'blue',
  'check-in-open': 'gold',
  overdue: 'orange',
  'in-use': 'green',
  completed: 'gray',
  cancelled: 'gray',
  expired: 'red'
}

/** 给用户的“为什么现在不能签到/取消”的解释 */
export function checkInHint(b: Booking, now: number): string | null {
  if (b.state !== 'RESERVED') return null
  if (now < b.slot) return `签到将在时段开始时开放`
  if (now >= b.deadline) return '签到时间已过，系统会自动释放座位'
  return null
}

export function slotOfBooking(b: Pick<Booking, 'slot'>) {
  return { start: b.slot, end: b.slot + HOUR }
}

export interface TimelineStep {
  key: string
  label: string
  at: number | null
  done: boolean
  tone: Tone
}

/** 预约生命周期时间线：只呈现后端返回的真实时间点 */
export function timeline(b: Booking, now: number): TimelineStep[] {
  const steps: TimelineStep[] = [
    { key: 'slot', label: '时段开始', at: b.slot, done: now >= b.slot, tone: 'blue' },
    { key: 'deadline', label: '签到截止', at: b.deadline, done: now >= b.deadline, tone: 'orange' }
  ]
  if (b.checkedAt != null) steps.push({ key: 'in', label: '已签到', at: b.checkedAt, done: true, tone: 'green' })
  if (b.leftAt != null) steps.push({ key: 'out', label: '已离座', at: b.leftAt, done: true, tone: 'gray' })
  if (b.state === 'CANCELLED') steps.push({ key: 'cancel', label: '已取消', at: null, done: true, tone: 'gray' })
  if (b.state === 'EXPIRED') steps.push({ key: 'expire', label: '超时释放并扣分', at: null, done: true, tone: 'red' })
  return steps.sort((a, c) => (a.at ?? Infinity) - (c.at ?? Infinity))
}

/** 页面顶部“当前预约”要突出展示哪一条：使用中 > 可签到 > 最近的待签到 > 已超时待处理 */
export function pickFeatured(items: Booking[], now: number): Booking | null {
  const by = (p: Phase) => items.filter((b) => phaseOf(b, now) === p)
  const inUse = by('in-use').sort((a, b) => b.slot - a.slot)
  if (inUse.length) return inUse[0]
  const open = by('check-in-open').sort((a, b) => a.deadline - b.deadline)
  if (open.length) return open[0]
  const upcoming = by('upcoming').sort((a, b) => a.slot - b.slot)
  if (upcoming.length) return upcoming[0]
  const overdue = by('overdue').sort((a, b) => b.slot - a.slot)
  return overdue[0] ?? null
}
