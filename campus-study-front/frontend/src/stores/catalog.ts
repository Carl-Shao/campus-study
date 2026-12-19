import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { seatApi } from '@/api'
import type { Seat } from '@/api/types'
import { buildBuildings } from '@/utils/building'
import { messageOf } from '@/api/errors'

const STALE_MS = 30_000

/** 座位目录（后端 Redis 缓存 60 秒，这里再做 30 秒内的请求合并） */
export const useCatalogStore = defineStore('catalog', () => {
  const seats = ref<Seat[]>([])
  const loadedAt = ref(0)
  const loading = ref(false)
  const error = ref<string | null>(null)
  let inflight: Promise<void> | null = null

  const buildings = computed(() => buildBuildings(seats.value))
  const byId = computed(() => new Map(seats.value.map((s) => [s.id, s])))
  const maintenance = computed(() => seats.value.filter((s) => s.status === 'MAINTENANCE'))
  const rooms = computed(() => buildings.value.flatMap((b) => b.rooms))

  function load(force = false): Promise<void> {
    if (!force && seats.value.length && Date.now() - loadedAt.value < STALE_MS) return Promise.resolve()
    if (inflight) return inflight
    loading.value = true
    inflight = seatApi
      .list()
      .then((list) => {
        seats.value = list
        loadedAt.value = Date.now()
        error.value = null
      })
      .catch((e) => {
        error.value = messageOf(e, '座位数据加载失败')
        throw e
      })
      .finally(() => {
        loading.value = false
        inflight = null
      })
    return inflight
  }

  /** 维修标记变更后，后端缓存在事务提交后失效，稍等再强制拉取 */
  async function reloadAfterChange() {
    await new Promise((r) => setTimeout(r, 250))
    await load(true)
  }

  return { seats, loading, error, buildings, byId, maintenance, rooms, load, reloadAfterChange }
})
