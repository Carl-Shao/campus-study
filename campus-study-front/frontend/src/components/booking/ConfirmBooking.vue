<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { Seat } from '@/api/types'
import { useBookingStore, type CreateOutcome } from '@/stores/bookings'
import { useAuthStore } from '@/stores/auth'
import { fmtSlotFull, fmtSlotRuns } from '@/utils/time'
import { BLACKLIST_BELOW, PENALTY_STEPS, nextPenalty } from '@/utils/credit'
import { SEAT_TYPE_TEXT } from '@/utils/seatState'

const props = defineProps<{ show: boolean; seat: Seat | null; slots: number[]; now: number }>()
const emit = defineEmits<{ 'update:show': [v: boolean]; done: [outcomes: CreateOutcome[]] }>()

const bookings = useBookingStore()
const auth = useAuthStore()
const router = useRouter()

const busy = ref(false)
const results = ref<CreateOutcome[] | null>(null)

watch(
  () => props.show,
  (v) => {
    if (v) results.value = null
  }
)

const failed = computed(() => results.value?.filter((r) => !r.ok) ?? [])
const okCount = computed(() => results.value?.filter((r) => r.ok).length ?? 0)
const next = computed(() => nextPenalty(auth.account?.consecutiveNoShows ?? 0))

async function submit() {
  if (!props.seat) return
  busy.value = true
  try {
    results.value = await bookings.create(props.seat.id, props.slots)
    emit('done', results.value)
  } finally {
    busy.value = false
  }
}
const close = () => emit('update:show', false)
function goReservations() {
  close()
  void router.push('/reservations')
}
</script>

<template>
  <n-modal :show="show" :mask-closable="!busy" :close-on-esc="!busy" @update:show="emit('update:show', $event)">
    <div class="dlg panel">
      <template v-if="!results">
        <h2>确认预约</h2>
        <div v-if="seat" class="seat">
          <div class="code num">{{ seat.seatCode }}</div>
          <div class="meta">
            {{ seat.building }} {{ seat.floorName }} · {{ seat.room }} 室 · {{ Number(seat.label) }} 号座
            <span class="muted">（{{ SEAT_TYPE_TEXT[seat.type] }}）</span>
          </div>
        </div>
        <div class="section-label">时段（{{ slots.length }} 个，每个整点单独预约）</div>
        <ul class="slots">
          <li v-for="s in slots" :key="s" class="num">{{ fmtSlotFull(s, now) }}</li>
        </ul>

        <div class="notice">
          <b>签到规则</b>
          <p>每个时段开始后需在签到截止前到座位签到，<template v-if="slots.length > 1">连续多个时段也要<b>逐个签到</b>，</template>逾期会自动释放座位并扣信用分。</p>
          <p class="muted">
            当前再违约一次扣 <b class="num">{{ next }}</b> 分（连续违约依次扣 {{ PENALTY_STEPS.join('、') }} 分），信用分低于
            {{ BLACKLIST_BELOW }} 将被拉黑。
          </p>
        </div>

        <div class="actions">
          <n-button size="large" :disabled="busy" @click="close">再看看</n-button>
          <n-button size="large" type="primary" :loading="busy" @click="submit">
            {{ busy ? '正在提交…' : `确认预约 ${fmtSlotRuns(slots)}` }}
          </n-button>
        </div>
      </template>

      <template v-else>
        <h2>{{ failed.length ? (okCount ? '部分预约成功' : '预约失败') : '预约成功' }}</h2>
        <p v-if="okCount" class="ok">已成功预约 <b class="num">{{ okCount }}</b> 个时段，请按时到座位签到。</p>
        <ul class="res">
          <li v-for="r in results" :key="r.slot" :class="r.ok ? 'good' : 'bad'">
            <span class="num">{{ fmtSlotFull(r.slot, now) }}</span>
            <span>{{ r.ok ? '已预约' : r.error }}</span>
          </li>
        </ul>
        <div class="actions">
          <n-button size="large" @click="close">继续选座</n-button>
          <n-button v-if="okCount" size="large" type="primary" @click="goReservations">查看我的预约</n-button>
        </div>
      </template>
    </div>
  </n-modal>
</template>

<style scoped>
.dlg {
  width: 460px;
  padding: 24px 26px;
  box-shadow: var(--shadow-pop);
}
h2 {
  margin: 0 0 16px;
  font: 700 18px var(--font-display);
}
.seat {
  padding: 14px 16px;
  background: var(--panel-3);
  border-radius: var(--radius);
  margin-bottom: 18px;
}
.code {
  font-size: 20px;
  font-weight: 800;
  color: var(--gold-soft);
}
.meta {
  margin-top: 2px;
  font-size: 13px;
  color: var(--text-2);
}
.slots {
  list-style: none;
  padding: 0;
  margin: 0 0 18px;
  display: grid;
  gap: 6px;
  max-height: 150px;
  overflow: auto;
}
.slots li {
  padding: 8px 12px;
  background: var(--panel-2);
  border-radius: 8px;
  font-size: 13px;
}
.notice {
  padding: 12px 14px;
  border: 1px solid var(--orange-line);
  background: var(--orange-bg);
  border-radius: var(--radius);
  font-size: 12.5px;
  color: #e3c9a6;
}
.notice p {
  margin: 4px 0 0;
}
.notice .muted {
  color: #b79a77;
}
.actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
}
.ok {
  margin: -6px 0 14px;
  color: var(--free);
  font-size: 13px;
}
.res {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 6px;
}
.res li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 12.5px;
}
.res li.good {
  background: var(--green-bg);
  color: var(--free);
}
.res li.bad {
  background: var(--red-bg);
  color: #e39aa2;
}
</style>
