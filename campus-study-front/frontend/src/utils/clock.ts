/**
 * 服务端时间校准。
 * 签到/取消的截止判断以服务端时钟为准，浏览器时钟偏差会让倒计时和按钮状态“骗人”，
 * 所以用响应头 Date 估算偏移量，倒计时一律走 nowSec()。
 */
let offsetMs = 0
let synced = false

export function syncServerClock(dateHeader?: string | null, clientNow = Date.now()) {
  if (!dateHeader) return
  const t = Date.parse(dateHeader)
  if (Number.isNaN(t)) return
  // Date 头只有秒精度（向下取整），取区间中点
  const next = t + 500 - clientNow
  // 偏移量抖动在 1.5s 内认为是网络延迟，不更新，避免倒计时来回跳
  if (!synced || Math.abs(next - offsetMs) > 1500) {
    offsetMs = next
    synced = true
  }
}

export const nowMs = () => Date.now() + offsetMs
export const nowSec = () => Math.floor(nowMs() / 1000)
export const clockOffsetMs = () => offsetMs

/** 仅测试使用 */
export function resetClock() {
  offsetMs = 0
  synced = false
}
