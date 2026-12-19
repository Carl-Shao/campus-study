import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { noticeApi } from '@/api'
import type { Notice } from '@/api/types'
import { useAuthStore } from './auth'

/** "booking-12-EXPIRED" → 12 */
export function bookingIdOf(n: Notice): number | null {
  const m = /^booking-(\d+)-/.exec(n.eventKey)
  return m ? Number(m[1]) : null
}

export const useNoticeStore = defineStore('notices', () => {
  const items = ref<Notice[]>([])
  const seen = ref<Set<string>>(new Set())
  const loaded = ref(false)
  const loading = ref(false)

  // 后端没有“已读”状态，已读记录只保存在本机浏览器（按用户区分）
  const storeKey = () => `campus.notices.seen.${useAuthStore().account?.id ?? 'anon'}`

  function restoreSeen() {
    try {
      const raw = localStorage.getItem(storeKey())
      seen.value = new Set(raw ? (JSON.parse(raw) as string[]) : [])
    } catch {
      seen.value = new Set()
    }
  }

  function persistSeen() {
    const live = new Set(items.value.map((n) => n.eventKey))
    const keep = [...seen.value].filter((k) => live.has(k))
    seen.value = new Set(keep)
    localStorage.setItem(storeKey(), JSON.stringify(keep))
  }

  const unread = computed(() => items.value.filter((n) => !seen.value.has(n.eventKey)).length)
  const isUnread = (n: Notice) => !seen.value.has(n.eventKey)

  async function load() {
    loading.value = true
    try {
      if (!loaded.value) restoreSeen()
      items.value = await noticeApi.mine()
      loaded.value = true
    } finally {
      loading.value = false
    }
  }

  function markAllRead() {
    for (const n of items.value) seen.value.add(n.eventKey)
    seen.value = new Set(seen.value)
    persistSeen()
  }

  function reset() {
    items.value = []
    seen.value = new Set()
    loaded.value = false
  }

  return { items, loaded, loading, unread, isUnread, load, markAllRead, reset }
})
