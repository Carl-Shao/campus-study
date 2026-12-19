import { onMounted, onUnmounted } from 'vue'

/**
 * 定时轮询：页面不可见时暂停，重新可见时立即补一次。
 * fn 抛出的异常由调用方自己处理，这里只负责节奏。
 */
export function usePolling(fn: () => unknown | Promise<unknown>, intervalMs: number, opts: { immediate?: boolean } = {}) {
  let timer: ReturnType<typeof setInterval> | undefined
  let running = false

  const tick = async () => {
    if (running || document.hidden) return
    running = true
    try {
      await fn()
    } catch {
      /* 轮询失败不打扰用户，下个周期重试 */
    } finally {
      running = false
    }
  }
  const onVisible = () => {
    if (!document.hidden) void tick()
  }

  onMounted(() => {
    if (opts.immediate) void tick()
    timer = setInterval(tick, intervalMs)
    document.addEventListener('visibilitychange', onVisible)
  })
  onUnmounted(() => {
    if (timer) clearInterval(timer)
    document.removeEventListener('visibilitychange', onVisible)
  })

  return { trigger: tick }
}
