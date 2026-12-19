import { describe, expect, it, beforeEach } from 'vitest'
import { HOUR, DAY, dayStart, fmtHM, fmtSlotFull, fmtSlotRuns, fromCivil, parts, dayLabel, fmtCountdown } from '../src/utils/time'
import { bookable, clockSeconds, isOpenAt, nextSevenDays, seatBlock } from '../src/utils/slots'
import { canCancel, canCheckIn, canLeave, phaseOf, pickFeatured, timeline } from '../src/utils/booking'
import { nextPenalty, violationsUntilBlocked, creditLevel } from '../src/utils/credit'
import { decodeToken, isExpired } from '../src/utils/jwt'
import { resetClock, syncServerClock, nowMs } from '../src/utils/clock'
import { buildStats, peakSlot, rateOf } from '../src/utils/stats'
import { heatColor } from '../src/utils/seatState'
import type { Booking, Report } from '../src/api/types'

// 2026-12-19 14:30:00 上海时间
const T = fromCivil(2026, 12, 19, 14) + 1800

describe('time（固定 Asia/Shanghai）', () => {
  it('civil ↔ epoch 往返', () => {
    const p = parts(T)
    expect([p.y, p.m, p.d, p.hh, p.mm, p.dow]).toEqual([2026, 12, 19, 14, 30, 6]) // 周六
    expect(fromCivil(1970, 1, 1)).toBe(-8 * HOUR)
  })
  it('跨日/跨月/闰年', () => {
    expect(parts(fromCivil(2028, 2, 29, 23) + 3599)).toMatchObject({ m: 2, d: 29, hh: 23, mm: 59 })
    expect(parts(fromCivil(2028, 2, 29, 23) + 3600)).toMatchObject({ m: 3, d: 1, hh: 0 })
  })
  it('dayStart 与格式化', () => {
    expect(dayStart(T)).toBe(fromCivil(2026, 12, 19))
    expect(fmtHM(T)).toBe('14:30')
    expect(dayLabel(T + DAY, T)).toBe('明天')
    expect(fmtSlotFull(fromCivil(2026, 12, 19, 15), T)).toBe('今天 15:00–16:00')
    expect(fmtSlotFull(fromCivil(2026, 12, 25, 9), T)).toBe('12/25 周五 09:00–10:00')
  })
  it('连续时段合并', () => {
    const s = fromCivil(2026, 12, 19, 9)
    expect(fmtSlotRuns([s, s + HOUR, s + 2 * HOUR, s + 5 * HOUR])).toBe('09:00–12:00、14:00–15:00')
  })
  it('倒计时', () => {
    expect(fmtCountdown(75)).toBe('01:15')
    expect(fmtCountdown(3725)).toBe('1:02:05')
  })
})

describe('slots（镜像后端 HourSlots / CampusBookingPolicy）', () => {
  const room = { openTime: '07:00:00', closeTime: '22:00:00' }
  it('七天内共 169 个整点时段，且都可预约', () => {
    const list = nextSevenDays(T)
    expect(list).toHaveLength(169)
    expect(list[0]).toBe(fromCivil(2026, 12, 19, 14))
    expect(list.every((s) => bookable(s, T))).toBe(true)
    expect(bookable(list[0] - HOUR, T)).toBe(false) // 上一个小时已结束
    expect(bookable(list[0] + 1, T)).toBe(false) // 非整点
  })
  it('开放时间判断：整段落在开放区间内', () => {
    expect(isOpenAt(room, fromCivil(2026, 12, 19, 7))).toBe(true)
    expect(isOpenAt(room, fromCivil(2026, 12, 19, 21))).toBe(true)
    expect(isOpenAt(room, fromCivil(2026, 12, 19, 22))).toBe(false)
    expect(isOpenAt(room, fromCivil(2026, 12, 19, 6))).toBe(false)
  })
  it('跨午夜的开放时间（22:00–02:00）', () => {
    const night = { openTime: '22:00:00', closeTime: '02:00:00' }
    expect(isOpenAt(night, fromCivil(2026, 12, 19, 23))).toBe(true)
    expect(isOpenAt(night, fromCivil(2026, 12, 20, 1))).toBe(true)
    expect(isOpenAt(night, fromCivil(2026, 12, 20, 2))).toBe(false)
    expect(isOpenAt(night, fromCivil(2026, 12, 19, 12))).toBe(false)
  })
  it('兼容 Jackson 数组格式的时间', () => {
    expect(clockSeconds([7, 0])).toBe(7 * 3600)
    expect(clockSeconds('07:30:15')).toBe(7 * 3600 + 1800 + 15)
    expect(clockSeconds(null)).toBeNull()
  })
  it('座位不可约条件', () => {
    expect(seatBlock({ roomEnabled: false, status: 'FREE' })).toBe('room-disabled')
    expect(seatBlock({ roomEnabled: true, status: 'MAINTENANCE' })).toBe('maintenance')
    expect(seatBlock({ roomEnabled: true, status: 'OCCUPIED' })).toBeNull() // OCCUPIED 只是展示标记，不阻止预约
  })
})

describe('booking 状态机', () => {
  const slot = fromCivil(2026, 12, 19, 15)
  const b = (o: Partial<Booking> = {}): Booking => ({ id: 1, userId: 2, seatId: 3, slot, state: 'RESERVED', checkedAt: null, leftAt: null, deadline: slot + 900, ...o })
  it('签到窗口 [slot, deadline)', () => {
    expect(canCheckIn(b(), slot - 1)).toBe(false)
    expect(canCheckIn(b(), slot)).toBe(true)
    expect(canCheckIn(b(), slot + 899)).toBe(true)
    expect(canCheckIn(b(), slot + 900)).toBe(false)
    expect(phaseOf(b(), slot - 10)).toBe('upcoming')
    expect(phaseOf(b(), slot + 10)).toBe('check-in-open')
    expect(phaseOf(b(), slot + 900)).toBe('overdue')
  })
  it('取消：截止前均可，使用中可离座', () => {
    expect(canCancel(b(), slot - 3600)).toBe(true)
    expect(canCancel(b(), slot + 900)).toBe(false)
    expect(canLeave(b({ state: 'CHECKED_IN' }))).toBe(true)
    expect(canLeave(b())).toBe(false)
  })
  it('当前预约优先级：使用中 > 可签到 > 待签到', () => {
    const upcoming = b({ id: 1, slot: slot + 7200, deadline: slot + 8100 })
    const open = b({ id: 2 })
    const inUse = b({ id: 3, state: 'CHECKED_IN', checkedAt: slot })
    expect(pickFeatured([upcoming, open], slot + 5)?.id).toBe(2)
    expect(pickFeatured([upcoming, open, inUse], slot + 5)?.id).toBe(3)
    expect(pickFeatured([upcoming], slot + 5)?.id).toBe(1)
    expect(pickFeatured([b({ state: 'CANCELLED' })], slot)).toBeNull()
  })
  it('时间线按时间排序且只含真实时间点', () => {
    const t = timeline(b({ state: 'COMPLETED', checkedAt: slot + 60, leftAt: slot + 1800 }), slot + 4000)
    expect(t.map((s) => s.key)).toEqual(['slot', 'in', 'out', 'deadline'].sort((x, y) => ({ slot, in: slot + 60, out: slot + 1800, deadline: slot + 900 } as Record<string, number>)[x] - ({ slot, in: slot + 60, out: slot + 1800, deadline: slot + 900 } as Record<string, number>)[y]))
  })
})

describe('credit 规则', () => {
  it('扣分阶梯 10/15/20', () => {
    expect([0, 1, 2, 3, 9].map(nextPenalty)).toEqual([10, 15, 20, 20, 20])
  })
  it('连续违约几次会被拉黑', () => {
    // 100 → 90 → 75 → 55
    expect(violationsUntilBlocked(100, 0)).toBe(3)
    expect(violationsUntilBlocked(90, 1)).toBe(2)
    expect(violationsUntilBlocked(55, 3)).toBe(0)
  })
  it('等级', () => {
    expect(creditLevel(95, false)).toBe('good')
    expect(creditLevel(70, false)).toBe('warn')
    expect(creditLevel(59, false)).toBe('danger')
    expect(creditLevel(100, true)).toBe('danger')
  })
})

describe('jwt 解析', () => {
  const enc = (o: object) => Buffer.from(JSON.stringify(o)).toString('base64url')
  it('解析 sub/role/exp，拒绝畸形令牌', () => {
    const tk = `x.${enc({ sub: '7', role: 'ADMIN', exp: 2000 })}.y`
    expect(decodeToken(tk)).toEqual({ sub: 7, role: 'ADMIN', exp: 2000 })
    expect(isExpired(decodeToken(tk), 2000)).toBe(true)
    expect(decodeToken('abc')).toBeNull()
    expect(decodeToken(`x.${enc({ sub: '7', role: 'ROOT', exp: 1 })}.y`)).toBeNull()
    expect(decodeToken(null)).toBeNull()
  })
})

describe('服务端时钟校准', () => {
  beforeEach(resetClock)
  it('用 Date 响应头估算偏移，小抖动不更新', () => {
    const client = 1_000_000_000_000
    syncServerClock(new Date(client + 60_000).toUTCString(), client) // 服务端快约 60s
    const first = nowMs() - Date.now()
    expect(Math.abs(first - 60_000)).toBeLessThan(1500)
    syncServerClock(new Date(client + 61_000).toUTCString(), client)
    expect(nowMs() - Date.now()).toBe(first)
  })
})

describe('统计聚合', () => {
  const seat = (id: number) => ({ id, building: '图书馆', floorName: '1F', room: '101' }) as never
  const cell = (slot: number, o: number, c: number) => ({ slot, room: { campus: 'x', building: '图书馆', floorName: '1F', room: '101' }, occupiedSeconds: o, capacitySeconds: c, rate: c ? o / c : 0 })
  const from = fromCivil(2026, 12, 19, 6)
  const report: Report = {
    rooms: [cell(from, 0, 3600), cell(from + HOUR, 1800, 3600), cell(from + 2 * HOUR, 3600, 3600)],
    heatmap: [1, 2].flatMap((id) => [0, 1, 2].map((i) => ({ slot: from + i * HOUR, seat: seat(id), occupiedSeconds: i * 1800, capacitySeconds: 3600, rate: 0 }))),
    violations: [{ userId: 1, username: 'a', count: 2 }]
  }
  it('汇总使用率、高峰、座位累计', () => {
    const m = buildStats(report, from, from + 3 * HOUR)
    expect(rateOf(m.total)).toBeCloseTo(0.5)
    expect(peakSlot(m)).toEqual({ slot: from + 2 * HOUR, rate: 1 })
    expect(rateOf(m.seats.get(1))).toBeCloseTo(0.5)
  })
  it('闭馆时段不计入分母', () => {
    const m = buildStats(report, from, from + 3 * HOUR, (_r, slot) => slot >= from + HOUR) // 第一个小时闭馆
    expect(m.total.c).toBe(7200)
    expect(rateOf(m.total)).toBeCloseTo(0.75)
    expect(m.bySlot.has(from)).toBe(false)
  })
})

describe('热力色阶', () => {
  it('端点与单调', () => {
    expect(heatColor(0)).toBe('#a8c6e6')
    expect(heatColor(1)).toBe('#e0654f')
    expect(heatColor(-5)).toBe(heatColor(0))
    expect(heatColor(2)).toBe(heatColor(1))
  })
})
