import type { Role } from '@/api/types'

export interface Claims {
  /** 用户 id */
  sub: number
  role: Role
  /** 过期时间（Unix 秒） */
  exp: number
}

/** 仅解析 payload 用于展示/路由判断；签名校验始终由服务端完成 */
export function decodeToken(token: string | null | undefined): Claims | null {
  if (!token) return null
  const seg = token.split('.')[1]
  if (!seg) return null
  try {
    const b64 = seg.replace(/-/g, '+').replace(/_/g, '/')
    const json = decodeURIComponent(
      atob(b64.padEnd(Math.ceil(b64.length / 4) * 4, '='))
        .split('')
        .map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
        .join('')
    )
    const p = JSON.parse(json)
    const sub = Number(p.sub)
    if (!Number.isFinite(sub) || sub <= 0 || typeof p.exp !== 'number') return null
    if (p.role !== 'STUDENT' && p.role !== 'ADMIN') return null
    return { sub, role: p.role, exp: p.exp }
  } catch {
    return null
  }
}

export const isExpired = (c: Claims | null, nowSec: number) => !c || c.exp <= nowSec
