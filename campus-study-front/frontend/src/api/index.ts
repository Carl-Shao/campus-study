import { call } from './http'
import type {
  Account,
  Booking,
  LoginResult,
  Notice,
  PageResult,
  Report,
  Seat,
  SeatCell
} from './types'

/* ───────── user 服务（网关：/api/auth/*、/api/users/me、/api/admin/users*） ───────── */

export const authApi = {
  register: (username: string, password: string) =>
    call<null>({ method: 'POST', url: '/auth/register', data: { username, password }, skipAuthRedirect: true }),
  login: (username: string, password: string) =>
    call<LoginResult>({ method: 'POST', url: '/auth/login', data: { username, password }, skipAuthRedirect: true }),
  logout: () => call<null>({ method: 'POST', url: '/auth/logout', skipAuthRedirect: true }),
  me: () => call<Account>({ method: 'GET', url: '/users/me' })
}

export const userAdminApi = {
  page: (page: number, size: number) =>
    call<PageResult<Account>>({ method: 'GET', url: '/admin/users', params: { page, size } }),
  setBlocked: (id: number, blocked: boolean) =>
    call<null>({ method: 'PUT', url: `/admin/users/${id}/blacklist`, params: { blocked } })
}

/* ───────── seat 服务（/api/seats、/api/admin/seats/{id}/maintenance） ───────── */

export const seatApi = {
  list: () => call<Seat[]>({ method: 'GET', url: '/seats' })
}

export const seatAdminApi = {
  setMaintenance: (id: number, enabled: boolean, reason?: string) =>
    call<null>({
      method: 'PUT',
      url: `/admin/seats/${id}/maintenance`,
      data: { enabled, reason: enabled ? reason || null : null }
    })
}

/* ───────── reservation 服务（/api/reservations*） ───────── */

export const reservationApi = {
  create: (seatId: number, slot: number) =>
    call<Booking>({ method: 'POST', url: '/reservations', data: { seatId, slot } }),
  mine: (page: number, size: number) =>
    call<PageResult<Booking>>({ method: 'GET', url: '/reservations', params: { page, size } }),
  checkIn: (id: number) => call<Booking>({ method: 'POST', url: `/reservations/${id}/check-in` }),
  cancel: (id: number) => call<Booking>({ method: 'POST', url: `/reservations/${id}/cancel` }),
  leave: (id: number) => call<Booking>({ method: 'POST', url: `/reservations/${id}/leave` }),
  /** 某个整点时段已被占用的座位 id */
  occupancy: (slot: number) =>
    call<number[]>({ method: 'GET', url: '/reservations/occupancy', params: { slot } })
}

/* ───────── notification 服务（/api/notifications） ───────── */

export const noticeApi = {
  mine: () => call<Notice[]>({ method: 'GET', url: '/notifications' })
}

/* ───────── statistics 服务（/api/admin/statistics*，仅管理员） ───────── */

export const statsApi = {
  /** 区间必须是整点且不超过 7 天；响应包含全部座位×时段明细，区间越长越大 */
  report: (from: number, to: number) =>
    call<Report>({ method: 'GET', url: '/admin/statistics', params: { from, to }, timeout: 90000 }),
  heatmapPage: (from: number, to: number, page: number, size: number) =>
    call<PageResult<SeatCell>>({
      method: 'GET',
      url: '/admin/statistics/heatmap',
      params: { from, to, page, size },
      timeout: 90000
    })
}
