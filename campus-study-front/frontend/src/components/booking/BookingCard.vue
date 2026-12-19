<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import type { Booking } from '@/api/types'
import { useCatalogStore } from '@/stores/catalog'
import { PHASE_TEXT, PHASE_TONE, canCancel, canCheckIn, canLeave, checkInHint, phaseOf } from '@/utils/booking'
import { fmtCountdown, fmtDuration, fmtHM, fmtSlotFull, HOUR } from '@/utils/time'

const props = defineProps<{ booking: Booking; now: number; busy?: boolean; big?: boolean }>()
const emit = defineEmits<{ checkIn: []; cancel: []; leave: []; detail: [] }>()

const catalog = useCatalogStore()
const router = useRouter()
const seat = computed(() => catalog.byId.get(props.booking.seatId))
const phase = computed(() => phaseOf(props.booking, props.now))

const status = computed(() => {
  const b = props.booking
  const left = (t: number) => t - props.now
  switch (phase.value) {
    case 'upcoming': {
      const s = left(b.slot)
      return s > 86400 ? `${Math.floor(s / 86400)} 天 ${Math.floor((s % 86400) / 3600)} 小时后开始` : `距开始 ${fmtCountdown(s)}`
    }
    case 'check-in-open':
      return `签到剩余 ${fmtCountdown(left(b.deadline))}`
    case 'overdue':
      return '已超过签到时间，系统正在释放座位'
    case 'in-use':
      return props.now >= b.slot + HOUR ? '时段已结束，请点击离座' : `已使用 ${fmtDuration(props.now - (b.checkedAt ?? b.slot))} · ${fmtHM(b.slot + HOUR)} 结束`
    case 'expired':
      return '超时未签到，已扣信用分'
    case 'completed':
      return b.leftAt ? `${fmtHM(b.checkedAt ?? b.slot)}–${fmtHM(b.leftAt)} 使用` : ''
    default:
      return ''
  }
})
const urgent = computed(() => phase.value === 'check-in-open' && props.booking.deadline - props.now < 300)
const hint = computed(() => checkInHint(props.booking, props.now))
const viewOnMap = () => seat.value && router.push({ path: '/booking', query: { seat: String(seat.value.id) } })
</script>

<template>
  <div class="card panel" :class="[`ph-${PHASE_TONE[phase]}`, { big }]">
    <div class="top">
      <div class="who" @click="emit('detail')">
        <div class="code num">{{ seat?.seatCode ?? `座位 #${booking.seatId}` }}</div>
        <div class="loc">
          <template v-if="seat">{{ seat.building }} {{ seat.floorName }} · {{ seat.room }} 室 · {{ Number(seat.label) }} 号座</template>
        </div>
      </div>
      <span class="tag" :class="PHASE_TONE[phase]"><i />{{ PHASE_TEXT[phase] }}</span>
    </div>

    <div class="time num">{{ fmtSlotFull(booking.slot, now) }}</div>
    <div v-if="status" class="status" :class="{ urgent }">{{ status }}</div>
    <div v-else-if="hint" class="status muted">{{ hint }}</div>

    <div class="actions">
      <n-button v-if="canCheckIn(booking, now)" type="primary" :loading="busy" @click="emit('checkIn')">立即签到</n-button>
      <n-button v-if="canLeave(booking)" type="primary" :loading="busy" @click="emit('leave')">离座</n-button>
      <n-button v-if="canCancel(booking, now)" secondary :disabled="busy" @click="emit('cancel')">取消预约</n-button>
      <n-button quaternary size="small" @click="viewOnMap">在地图中查看</n-button>
      <n-button quaternary size="small" @click="emit('detail')">详情</n-button>
    </div>
  </div>
</template>

<style scoped>
.card {
  padding: 18px 20px;
}
.card.big {
  padding: 24px 28px;
  border-color: var(--gold-deep);
  background: linear-gradient(135deg, #1f1c16 0%, var(--panel) 55%);
}
.top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}
.who {
  cursor: pointer;
}
.code {
  font-size: 17px;
  font-weight: 800;
  color: var(--gold-soft);
}
.big .code {
  font-size: 24px;
}
.loc {
  font-size: 12.5px;
  color: var(--muted);
  margin-top: 2px;
}
.time {
  margin-top: 14px;
  font-size: 15px;
  font-weight: 700;
}
.big .time {
  font-size: 20px;
}
.status {
  margin-top: 4px;
  font-size: 13px;
  color: var(--text-2);
}
.big .status {
  font-size: 15px;
}
.status.urgent {
  color: var(--repair);
  font-weight: 600;
}
.actions {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
