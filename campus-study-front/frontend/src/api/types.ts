/**
 * 与后端 core 模块 DTO 一一对应（cn.campus.core.common.dto.*）。
 * 时间字段除特别说明外均为 Unix 秒；slot 是整点时段的起始秒。
 */

export interface Result<T> {
  errno: number
  errmsg: string
  data: T
}

export interface PageResult<T> {
  total: number
  page: number
  size: number
  items: T[]
}

export type Role = 'STUDENT' | 'ADMIN'

export interface Account {
  id: number
  username: string
  role: Role
  /** 信用分 0～100 */
  credit: number
  blocked: boolean
  consecutiveNoShows: number
}

export type SeatStatus = 'FREE' | 'OCCUPIED' | 'MAINTENANCE'
export type SeatType = 'STANDARD' | 'WINDOW' | 'POWER' | 'WINDOW_POWER'

export interface Seat {
  id: number
  campus: string
  building: string
  /** 楼层，如 "2F" */
  floorName: string
  /** 房间号，如 "201" */
  room: string
  /** 房内座位号，如 "01" */
  label: string
  roomId: number
  type: SeatType
  status: SeatStatus
  /** 全局座位编号，如 LIB-1A-01 */
  seatCode: string
  /** 同一桌组/同一行座位共享的编号 */
  lineNo: number
  posX: number
  posY: number
  /** 朝向（弧度） */
  rotation: number
  statusReason: string | null
  roomEnabled: boolean
  /** "07:00:00"；Jackson 也可能输出 [7,0] */
  openTime: string | number[] | null
  closeTime: string | number[] | null
}

export type BookingState = 'RESERVED' | 'CHECKED_IN' | 'CANCELLED' | 'EXPIRED' | 'COMPLETED'

export interface Booking {
  id: number
  userId: number
  seatId: number
  slot: number
  state: BookingState
  checkedAt: number | null
  leftAt: number | null
  /** 签到截止时间 */
  deadline: number
}

export interface Notice {
  eventKey: string
  userId: number
  kind: string
  message: string
}

export interface RoomRef {
  campus: string
  building: string
  floorName: string
  room: string
}

export interface SeatCell {
  slot: number
  seat: Seat
  occupiedSeconds: number
  capacitySeconds: number
  rate: number
}

export interface RoomCell {
  slot: number
  room: RoomRef
  occupiedSeconds: number
  capacitySeconds: number
  rate: number
}

export interface Violation {
  userId: number
  username: string | null
  count: number
}

export interface Report {
  heatmap: SeatCell[]
  rooms: RoomCell[]
  violations: Violation[]
}

export interface LoginResult {
  token: string
}
