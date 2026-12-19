import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { reservationApi } from '@/api'
import type { Booking } from '@/api/types'
import { isActive } from '@/utils/booking'
import { ApiError, messageOf } from '@/api/errors'
import { useAuthStore } from './auth'

const PAGE = 50

export interface CreateOutcome {
  slot: number
  ok: boolean
  booking?: Booking
  error?: string
  errno?: number
}

export const useBookingStore = defineStore('bookings', () => {
  const items = ref<Booking[]>([])
  const total = ref(0)
  const pageLoaded = ref(0)
  const loading = ref(false)
  const loaded = ref(false)
  const error = ref<string | null>(null)

  const hasMore = computed(() => pageLoaded.value * PAGE < total.value)
  const active = computed(() => items.value.filter(isActive))
  /** slot → 我在该时段的有效预约（后端保证同一时段最多一条） */
  const activeBySlot = computed(() => {
    const m = new Map<number, Booking>()
    for (const b of active.value) m.set(b.slot, b)
    return m
  })

  function merge(list: Booking[]) {
    const m = new Map(items.value.map((b) => [b.id, b]))
    for (const b of list) m.set(b.id, b)
    items.value = [...m.values()].sort((a, b) => b.id - a.id)
  }

  function put(b: Booking) {
    merge([b])
  }

  async function refresh() {
    loading.value = true
    try {
      const r = await reservationApi.mine(1, PAGE)
      merge(r.items)
      total.value = r.total
      pageLoaded.value = Math.max(pageLoaded.value, 1)
      loaded.value = true
      error.value = null
    } catch (e) {
      error.value = messageOf(e, '预约记录加载失败')
      throw e
    } finally {
      loading.value = false
    }
  }

  async function loadMore() {
    if (!hasMore.value || loading.value) return
    loading.value = true
    try {
      const next = pageLoaded.value + 1
      const r = await reservationApi.mine(next, PAGE)
      merge(r.items)
      total.value = r.total
      pageLoaded.value = next
    } finally {
      loading.value = false
    }
  }

  /**
   * 后端一次只预约一个整点时段，多个时段逐个提交。
   * 返回每个时段的结果，由界面决定如何提示部分成功。
   */
  async function create(seatId: number, slots: number[]): Promise<CreateOutcome[]> {
    const out: CreateOutcome[] = []
    for (const slot of [...slots].sort((a, b) => a - b)) {
      try {
        const booking = await reservationApi.create(seatId, slot)
        put(booking)
        out.push({ slot, ok: true, booking })
      } catch (e) {
        out.push({ slot, ok: false, error: messageOf(e), errno: e instanceof ApiError ? e.errno : undefined })
        // 登录失效、黑名单等不会因为换时段而成功，不再继续
        if (e instanceof ApiError && (e.isAuth || e.errno === 41004)) break
      }
    }
    await refresh().catch(() => {})
    return out
  }

  async function checkIn(id: number) {
    const b = await reservationApi.checkIn(id)
    put(b)
    useAuthStore().refreshAccountSoon()
    return b
  }

  async function cancel(id: number) {
    const b = await reservationApi.cancel(id)
    put(b)
    return b
  }

  async function leave(id: number) {
    const b = await reservationApi.leave(id)
    put(b)
    return b
  }

  function reset() {
    items.value = []
    total.value = 0
    pageLoaded.value = 0
    loaded.value = false
    error.value = null
  }

  return { items, total, loading, loaded, error, hasMore, active, activeBySlot, refresh, loadMore, create, checkIn, cancel, leave, put, reset }
})
