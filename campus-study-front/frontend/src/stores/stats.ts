import { ref } from 'vue'
import { defineStore } from 'pinia'
import { statsApi } from '@/api'
import { buildStats, type StatsModel } from '@/utils/stats'
import { messageOf } from '@/api/errors'
import { useCatalogStore } from './catalog'
import { isOpenAt } from '@/utils/slots'

const TTL_MS = 60_000

/** 统计报表：总览页和分析页共用，同一区间 60 秒内不重复请求（响应体很大） */
export const useStatsStore = defineStore('stats', () => {
  const model = ref<StatsModel | null>(null)
  const loading = ref(false)
  const error = ref<string | null>(null)
  let key = ''
  let at = 0
  let seq = 0

  async function load(from: number, to: number, force = false) {
    const k = `${from}-${to}`
    if (!force && model.value && key === k && Date.now() - at < TTL_MS) return model.value
    const mine = ++seq
    loading.value = true
    error.value = null
    try {
      const report = await statsApi.report(from, to)
      if (mine !== seq) return model.value // 已有更新的请求，丢弃过期结果
      const catalog = useCatalogStore()
      const hours = new Map(catalog.rooms.map((r) => [`${r.building}|${r.floorName}|${r.room}`, r]))
      // 房间不在目录里（刚新增）时按开放处理
      model.value = buildStats(report, from, to, (room, slot) => {
        const r = hours.get(`${room.building}|${room.floorName}|${room.room}`)
        return !r || (r.enabled && isOpenAt(r, slot))
      })
      key = k
      at = Date.now()
      return model.value
    } catch (e) {
      if (mine === seq) error.value = messageOf(e, '统计数据加载失败')
      throw e
    } finally {
      if (mine === seq) loading.value = false
    }
  }

  return { model, loading, error, load }
})
