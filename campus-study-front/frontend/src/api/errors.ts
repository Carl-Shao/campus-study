/** 后端 Reason 枚举中的业务错误码（cn.campus.core.exception.Reason） */
export const ERRNO = {
  INVALID_PARAMETER: 40000,
  UNAUTHENTICATED: 40001,
  FORBIDDEN: 40003,
  NOT_FOUND: 40004,
  INVALID_SLOT: 41001,
  CHECK_IN_CLOSED: 41002,
  CANNOT_CANCEL: 41003,
  BLACKLISTED: 41004,
  SLOT_TAKEN: 41005,
  CANNOT_LEAVE: 41006,
  USER_NOT_FOUND: 42001,
  SEAT_NOT_FOUND: 43001,
  SEAT_DISABLED: 43002,
  SEAT_CLOSED: 43003,
  INTERNAL_ERROR: 50000,
  /** 前端自定义：请求没有到达服务端 */
  NETWORK: -1,
  TIMEOUT: -2
} as const

export class ApiError extends Error {
  constructor(
    public readonly errno: number,
    message: string,
    public readonly status = 0
  ) {
    super(message)
    this.name = 'ApiError'
  }

  get isAuth() {
    return this.errno === ERRNO.UNAUTHENTICATED || this.status === 401
  }
}

/** 给用户看的文案：优先使用后端 errmsg，网络类错误给出可操作的提示 */
export function messageOf(e: unknown, fallback = '操作失败，请稍后重试'): string {
  if (e instanceof ApiError) {
    if (e.errno === ERRNO.NETWORK) return '无法连接服务，请检查网络后重试'
    if (e.errno === ERRNO.TIMEOUT) return '服务响应超时，请稍后重试'
    if (e.errno === ERRNO.INTERNAL_ERROR) return '服务暂时不可用，请稍后重试'
    return e.message || fallback
  }
  if (e instanceof Error && e.message) return e.message
  return fallback
}
