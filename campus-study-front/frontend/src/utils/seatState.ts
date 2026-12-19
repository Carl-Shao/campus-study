import type { Seat } from '@/api/types'

/** 座位在地图上的展示状态（由页面根据时段占用、维修标记、我的预约等计算出来） */
export type VisualState = 'free' | 'maintenance' | 'occupied' | 'closed' | 'mine' | 'selected'

export interface SeatVisual {
  state: VisualState
  /** 被筛选条件淡化 */
  dim?: boolean
  /** 热力模式：0~1 的使用率；null 表示无数据（如维修中、未开放） */
  heat?: number | null
  /** 悬浮提示的补充一行 */
  note?: string
}

export const STATE_META: Record<VisualState, { label: string; color: string }> = {
  free: { label: '空闲', color: '#5da987' },
  maintenance: { label: '保修中', color: '#dd8434' },
  occupied: { label: '已被预约', color: '#c25a68' },
  closed: { label: '不可用', color: '#7a828e' },
  mine: { label: '我的座位', color: '#6ea3dd' },
  selected: { label: '已选', color: '#e9c46a' }
}

const HEAT_STOPS: [number, [number, number, number]][] = [
  [0, [0xa8, 0xc6, 0xe6]],
  [0.35, [0x6f, 0xa8, 0xd8]],
  [0.65, [0xd9, 0xb8, 0x79]],
  [1, [0xe0, 0x65, 0x4f]]
]

export function heatColor(t: number): string {
  const x = Math.min(1, Math.max(0, t))
  for (let i = 1; i < HEAT_STOPS.length; i++) {
    const [t1, c1] = HEAT_STOPS[i]
    const [t0, c0] = HEAT_STOPS[i - 1]
    if (x <= t1) {
      const k = (x - t0) / (t1 - t0)
      const rgb = c0.map((v, j) => Math.round(v + (c1[j] - v) * k))
      return '#' + rgb.map((v) => v.toString(16).padStart(2, '0')).join('')
    }
  }
  return '#e0654f'
}

export const HEAT_GRADIENT = `linear-gradient(90deg, ${[0, 0.35, 0.65, 1].map(heatColor).join(', ')})`

export function visualColor(v: SeatVisual | undefined, heatMode: boolean): string {
  if (!v) return STATE_META.closed.color
  if (heatMode) {
    if (v.state === 'selected') return STATE_META.selected.color
    return v.heat == null ? STATE_META.closed.color : heatColor(v.heat)
  }
  return STATE_META[v.state].color
}

export const SEAT_TYPE_TEXT: Record<Seat['type'], string> = {
  STANDARD: '普通座位',
  WINDOW: '靠窗座位',
  POWER: '带插座',
  WINDOW_POWER: '靠窗 · 带插座'
}

export const hasPower = (s: Pick<Seat, 'type'>) => s.type === 'POWER' || s.type === 'WINDOW_POWER'
