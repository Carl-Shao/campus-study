import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { authApi } from '@/api'
import { setHttpHandlers } from '@/api/http'
import type { Account } from '@/api/types'
import { ApiError } from '@/api/errors'
import { decodeToken, isExpired } from '@/utils/jwt'
import { nowSec } from '@/utils/clock'
import { message } from '@/ui/discrete'
import { useBookingStore } from './bookings'
import { useNoticeStore } from './notices'

const TOKEN_KEY = 'campus.token'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem(TOKEN_KEY))
  const account = ref<Account | null>(null)

  const claims = computed(() => decodeToken(token.value))
  const isAuthed = computed(() => !!claims.value && !isExpired(claims.value, nowSec()))
  const role = computed(() => account.value?.role ?? claims.value?.role ?? null)
  const isAdmin = computed(() => role.value === 'ADMIN')
  const homePath = computed(() => (isAdmin.value ? '/admin' : '/'))

  let expiryTimer: ReturnType<typeof setTimeout> | undefined
  const refreshTimers: ReturnType<typeof setTimeout>[] = []

  function scheduleExpiry() {
    if (expiryTimer) clearTimeout(expiryTimer)
    const c = claims.value
    if (!c) return
    // setTimeout 上限约 24.8 天，JWT 只有 24 小时，不会溢出
    const ms = Math.max(0, (c.exp - nowSec()) * 1000)
    expiryTimer = setTimeout(() => void handleUnauthorized('登录已过期，请重新登录'), ms)
  }

  function setToken(t: string | null) {
    token.value = t
    if (t) localStorage.setItem(TOKEN_KEY, t)
    else localStorage.removeItem(TOKEN_KEY)
    scheduleExpiry()
  }

  function clear() {
    setToken(null)
    account.value = null
    refreshTimers.splice(0).forEach(clearTimeout)
    useBookingStore().reset()
    useNoticeStore().reset()
  }

  async function login(username: string, password: string) {
    const { token: t } = await authApi.login(username, password)
    setToken(t)
    try {
      await fetchMe()
    } catch (e) {
      clear()
      throw e
    }
  }

  async function register(username: string, password: string) {
    await authApi.register(username, password)
  }

  async function fetchMe() {
    account.value = await authApi.me()
    return account.value
  }

  /** 签到/违约的信用变更经由 outbox 异步生效（几秒内），延迟再取一次账号 */
  function refreshAccountSoon() {
    for (const ms of [4000, 10000]) {
      refreshTimers.push(setTimeout(() => void fetchMe().catch(() => {}), ms))
    }
  }

  async function logout() {
    try {
      if (token.value) await authApi.logout()
    } catch {
      /* 令牌已失效或网络异常，本地照常登出 */
    }
    clear()
    const { default: router } = await import('@/router')
    await router.replace({ name: 'login' })
  }

  async function handleUnauthorized(msg = '登录状态已失效，请重新登录') {
    if (!token.value) return
    clear()
    message.warning(msg)
    const { default: router } = await import('@/router')
    const cur = router.currentRoute.value
    if (cur.name !== 'login') {
      await router.replace({ name: 'login', query: cur.fullPath === '/' ? {} : { redirect: cur.fullPath } })
    }
  }

  /** 应用启动：恢复会话 */
  async function bootstrap() {
    if (!token.value || !isAuthed.value) {
      clear()
      return
    }
    scheduleExpiry()
    try {
      await fetchMe()
    } catch (e) {
      if (e instanceof ApiError && e.isAuth) clear()
      // 网络类错误：保留令牌，进入页面后由具体请求提示
    }
  }

  setHttpHandlers({ getToken: () => token.value, onUnauthorized: () => void handleUnauthorized() })

  return { token, account, claims, isAuthed, role, isAdmin, homePath, login, register, fetchMe, logout, bootstrap, refreshAccountSoon }
})
