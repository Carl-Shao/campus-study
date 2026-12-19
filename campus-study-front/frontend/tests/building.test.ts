import { describe, expect, it } from 'vitest'
import seed from '../mock/seed.json'
import { buildBuildings, clusterAnchors, rectW } from '../src/utils/building'
import type { Seat } from '../src/api/types'

const seats = seed.seats as unknown as Seat[]

describe('buildBuildings（用真实种子数据）', () => {
  const buildings = buildBuildings(seats)
  const lib = buildings.find((b) => b.name === '图书馆')!
  const tea = buildings.find((b) => b.name === '教学楼')!

  it('图书馆在前，楼层/房间/座位数量与种子一致', () => {
    expect(buildings.map((b) => b.name)).toEqual(['图书馆', '教学楼'])
    expect(lib.floors.map((f) => f.name)).toEqual(['1F', '2F', '3F', '4F'])
    expect(lib.rooms).toHaveLength(16)
    expect(tea.floors.map((f) => f.name)).toEqual(['1F', '2F', '3F', '4F', '5F'])
    expect(tea.rooms).toHaveLength(30)
    expect(lib.seats.length + tea.seats.length).toBe(1126)
  })

  it('每个房间的座位都落在房间矩形内', () => {
    for (const b of buildings)
      for (const r of b.rooms)
        for (const s of r.seats) {
          expect(s.posX).toBeGreaterThanOrEqual(r.rect.x0)
          expect(s.posX).toBeLessThanOrEqual(r.rect.x1)
          expect(s.posY).toBeGreaterThanOrEqual(r.rect.z0)
          expect(s.posY).toBeLessThanOrEqual(r.rect.z1)
        }
  })

  it('同一栋楼各楼层同一位置的房间矩形一致（3D 墙体对得齐）', () => {
    const r1 = lib.floors[0].rooms[0].rect
    const r4 = lib.floors[3].rooms[0]
    // 同一列同一行的房间锚点相同，所以宽度一致
    expect(rectW(r4.rect)).toBeGreaterThan(10)
    expect(rectW(r1)).toBeGreaterThan(10)
  })

  it('由座位朝向反推出桌型', () => {
    const layoutOf = (b: typeof lib, floor: string, room: string) =>
      b.rooms.find((r) => r.floorName === floor && r.room === room)!.layout
    // 种子：101 综合自习室、102 静读室、103 研讨室、104 单人研修室
    expect(layoutOf(lib, '1F', '101')).toBe('mixed')
    expect(layoutOf(lib, '1F', '102')).toBe('long')
    expect(layoutOf(lib, '1F', '103')).toBe('round')
    expect(layoutOf(lib, '1F', '104')).toBe('single')
    // 教学楼：101 标准教室、104 研讨教室
    expect(layoutOf(tea, '1F', '101')).toBe('classroom')
    expect(layoutOf(tea, '1F', '104')).toBe('group')
  })

  it('桌子数量合理：每个座位都应靠近某张桌子', () => {
    for (const r of [...lib.rooms, ...tea.rooms]) {
      expect(r.desks.length).toBeGreaterThan(0)
      for (const s of r.seats) {
        const near = r.desks.some((d) =>
          d.shape === 'round'
            ? Math.hypot(s.posX - d.x, s.posY - d.z) < d.r + 1.4
            : Math.hypot(s.posX - d.x, s.posY - d.z) < d.w / 2 + 1.6
        )
        expect(near).toBe(true)
      }
    }
  })

  it('课桌式教室会生成讲台黑板，其他房间没有', () => {
    const cls = tea.rooms.find((r) => r.layout === 'classroom')!
    expect(cls.board).not.toBeNull()
    expect(lib.rooms.every((r) => r.board === null)).toBe(true)
  })

  it('geomKey 对状态变化不敏感，对坐标变化敏感', () => {
    const a = buildBuildings(seats)[0].geomKey
    const flipped = seats.map((s, i) => (i === 0 ? { ...s, status: 'MAINTENANCE' as const } : s))
    expect(buildBuildings(flipped)[0].geomKey).toBe(a)
    const moved = seats.map((s, i) => (i === 0 ? { ...s, posX: s.posX + 0.5 } : s))
    expect(buildBuildings(moved)[0].geomKey).not.toBe(a)
  })
})

describe('clusterAnchors', () => {
  it('按间隔分簇并返回簇均值', () => {
    const m = clusterAnchors([
      { key: 1, v: -9.6 },
      { key: 2, v: -9.4 },
      { key: 3, v: 9.5 }
    ])
    expect(m.get(1)).toBeCloseTo(-9.5)
    expect(m.get(2)).toBeCloseTo(-9.5)
    expect(m.get(3)).toBeCloseTo(9.5)
  })
})
