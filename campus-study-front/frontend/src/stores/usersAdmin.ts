import { ref } from 'vue'
import { defineStore } from 'pinia'
import { userAdminApi } from '@/api'
import type { Account } from '@/api/types'

const ALL_PAGE = 200 // 后端 size 上限

/** 管理员用户列表。后端只有分页接口，没有搜索，所以“搜索/筛选”需要先把全部用户载入 */
export const useUsersAdminStore = defineStore('usersAdmin', () => {
  const all = ref<Account[] | null>(null)
  const total = ref(0)
  const loadingAll = ref(false)
  let inflight: Promise<Account[]> | null = null

  async function loadAll(force = false): Promise<Account[]> {
    if (all.value && !force) return all.value
    if (inflight) return inflight
    loadingAll.value = true
    inflight = (async () => {
      const first = await userAdminApi.page(1, ALL_PAGE)
      const pages = Math.max(1, Math.ceil(first.total / ALL_PAGE))
      const rest = await Promise.all(
        Array.from({ length: pages - 1 }, (_, i) => userAdminApi.page(i + 2, ALL_PAGE))
      )
      const list = [first, ...rest].flatMap((p) => p.items)
      all.value = list
      total.value = first.total
      return list
    })().finally(() => {
      loadingAll.value = false
      inflight = null
    })
    return inflight
  }

  async function setBlocked(id: number, blocked: boolean) {
    await userAdminApi.setBlocked(id, blocked)
    if (all.value) all.value = all.value.map((u) => (u.id === id ? { ...u, blocked } : u))
  }

  return { all, total, loadingAll, loadAll, setBlocked }
})
