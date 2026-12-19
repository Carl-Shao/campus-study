import { reactive } from 'vue'
import { reservationApi } from '@/api'

const FRESH_MS = 15_000

/**
 * 按时段缓存“已被预约的座位 id”。
 * 后端 /reservations/occupancy 每次只查一个整点时段，多选时段就并行查多个。
 */
export function useOccupancy() {
  const cache = reactive(new Map<number, { ids: Set<number>; at: number }>())
  const failed = reactive({ value: false })

  async function ensure(slots: number[], force = false) {
    const stale = slots.filter((s) => force || !cache.has(s) || Date.now() - cache.get(s)!.at > FRESH_MS)
    if (!stale.length) return
    const res = await Promise.allSettled(stale.map((s) => reservationApi.occupancy(s)))
    let bad = false
    res.forEach((r, i) => {
      if (r.status === 'fulfilled') cache.set(stale[i], { ids: new Set(r.value), at: Date.now() })
      else bad = true
    })
    failed.value = bad
  }

  function union(slots: number[]): Set<number> {
    const out = new Set<number>()
    for (const s of slots) for (const id of cache.get(s)?.ids ?? []) out.add(id)
    return out
  }

  return { ensure, union, failed, cache }
}
