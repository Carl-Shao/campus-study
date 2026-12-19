import { ref } from 'vue'
import type { Booking } from '@/api/types'
import { useBookingStore } from '@/stores/bookings'
import { useNoticeStore } from '@/stores/notices'
import { messageOf } from '@/api/errors'
import { dialog, message } from '@/ui/discrete'

/** 签到 / 取消 / 离座：同一套交互在“我的预约”列表、详情抽屉里复用 */
export function useBookingActions() {
  const bookings = useBookingStore()
  const notices = useNoticeStore()
  const busy = ref<number | null>(null)

  async function run(b: Booking, fn: () => Promise<unknown>, ok: string) {
    busy.value = b.id
    try {
      await fn()
      message.success(ok)
    } catch (e) {
      message.error(messageOf(e))
      // 状态可能已被服务端改变（例如刚好超时），重新同步
      await bookings.refresh().catch(() => {})
    } finally {
      busy.value = null
      void notices.load().catch(() => {})
    }
  }

  const checkIn = (b: Booking) => run(b, () => bookings.checkIn(b.id), '签到成功，祝学习愉快')
  const leave = (b: Booking) => run(b, () => bookings.leave(b.id), '已离座，座位已释放')
  const cancel = (b: Booking) =>
    new Promise<void>((resolve) => {
      dialog.warning({
        title: '取消这次预约？',
        content: '取消后座位会立即释放给其他同学。取消不会扣信用分。',
        positiveText: '取消预约',
        negativeText: '再想想',
        onPositiveClick: async () => {
          await run(b, () => bookings.cancel(b.id), '预约已取消')
          resolve()
        },
        onNegativeClick: () => resolve(),
        onClose: () => resolve()
      })
    })

  return { busy, checkIn, leave, cancel }
}
