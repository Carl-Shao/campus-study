import { getCurrentInstance, onMounted, onUnmounted, ref } from 'vue'
import { nowSec } from '@/utils/clock'

// 全应用共享一个 1 秒定时器，组件挂载时订阅，全部卸载后停止
const now = ref(nowSec())
let subscribers = 0
let timer: ReturnType<typeof setInterval> | undefined

function start() {
  subscribers++
  if (subscribers === 1) {
    now.value = nowSec()
    timer = setInterval(() => (now.value = nowSec()), 1000)
  }
}
function stop() {
  subscribers = Math.max(0, subscribers - 1)
  if (subscribers === 0 && timer) {
    clearInterval(timer)
    timer = undefined
  }
}

/** 响应式的“服务端当前时间（秒）”，每秒更新 */
export function useNow() {
  if (getCurrentInstance()) {
    onMounted(start)
    onUnmounted(stop)
  }
  return now
}
