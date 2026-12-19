import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import type { Result } from './types'
import { ApiError, ERRNO } from './errors'
import { syncServerClock } from '@/utils/clock'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** 登录/注册接口的 401 是业务结果，不触发“登录过期”跳转 */
    skipAuthRedirect?: boolean
  }
}

interface Handlers {
  getToken: () => string | null
  onUnauthorized: () => void
}

let handlers: Handlers = { getToken: () => null, onUnauthorized: () => {} }

/** 由 auth store 注入，避免 api 层与 store 循环依赖 */
export function setHttpHandlers(h: Handlers) {
  handlers = h
}

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE ?? '/api',
  timeout: 20000
})

http.interceptors.request.use((cfg) => {
  const token = handlers.getToken()
  if (token) cfg.headers.set('Authorization', `Bearer ${token}`)
  return cfg
})

http.interceptors.response.use(
  (res) => {
    syncServerClock(res.headers?.date)
    const body = res.data as Result<unknown> | undefined
    if (body && typeof body === 'object' && 'errno' in body && body.errno !== 0) {
      throw new ApiError(body.errno, body.errmsg, res.status)
    }
    return res
  },
  (err: AxiosError<Partial<Result<unknown>>>) => {
    if (err instanceof ApiError) throw err
    if (err.code === 'ECONNABORTED') throw new ApiError(ERRNO.TIMEOUT, '请求超时')
    if (!err.response) throw new ApiError(ERRNO.NETWORK, '网络异常')
    syncServerClock(err.response.headers?.date as string | undefined)
    const { status, data } = err.response
    const apiErr = new ApiError(
      typeof data?.errno === 'number' ? data.errno : status,
      data?.errmsg || `请求失败（HTTP ${status}）`,
      status
    )
    if (apiErr.isAuth && !err.config?.skipAuthRedirect) handlers.onUnauthorized()
    throw apiErr
  }
)

/** 发起请求并直接返回 Result.data */
export async function call<T>(config: AxiosRequestConfig): Promise<T> {
  const res = await http.request<Result<T>>(config)
  return res.data.data
}
