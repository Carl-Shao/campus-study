<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { Booking } from '@/api/types'
import { useBookingStore } from '@/stores/bookings'
import { useAuthStore } from '@/stores/auth'
import { useCatalogStore } from '@/stores/catalog'
import { useNow } from '@/composables/useNow'
import { useBookingActions } from '@/composables/useBookingActions'
import { PHASE_TEXT, PHASE_TONE, canCancel, canCheckIn, canLeave, isActive, phaseOf, pickFeatured, timeline } from '@/utils/booking'
import { fmtHMS, fmtSlotFull } from '@/utils/time'
import { SEAT_TYPE_TEXT } from '@/utils/seatState'
import BookingCard from '@/components/booking/BookingCard.vue'
import StateBlock from '@/components/common/StateBlock.vue'

const bookings = useBookingStore()
const auth = useAuthStore()
const catalog = useCatalogStore()
const router = useRouter()
const now = useNow()
const { busy, checkIn, leave, cancel } = useBookingActions()

type Filter = 'all' | 'active' | 'completed' | 'cancelled' | 'expired'
const filter = ref<Filter>('all')
const detailId = ref<number | null>(null)
const detail = computed(() => bookings.items.find((b) => b.id === detailId.value) ?? null)
const detailSeat = computed(() => (detail.value ? catalog.byId.get(detail.value.seatId) : undefined))

const featured = computed(() => pickFeatured(bookings.items, now.value))
const counts = computed(() => ({
  all: bookings.items.length,
  active: bookings.items.filter(isActive).length,
  completed: bookings.items.filter((b) => b.state === 'COMPLETED').length,
  cancelled: bookings.items.filter((b) => b.state === 'CANCELLED').length,
  expired: bookings.items.filter((b) => b.state === 'EXPIRED').length
}))
const filters: { key: Filter; label: string }[] = [
  { key: 'all', label: '全部' },
  { key: 'active', label: '进行中' },
  { key: 'completed', label: '已完成' },
  { key: 'cancelled', label: '已取消' },
  { key: 'expired', label: '超时释放' }
]
const rows = computed(() =>
  bookings.items.filter((b) => {
    if (b.id === featured.value?.id && filter.value === 'all') return false // 已在顶部突出展示
    switch (filter.value) {
      case 'active':
        return isActive(b)
      case 'completed':
        return b.state === 'COMPLETED'
      case 'cancelled':
        return b.state === 'CANCELLED'
      case 'expired':
        return b.state === 'EXPIRED'
      default:
        return true
    }
  })
)

onMounted(() => void bookings.refresh().catch(() => {}))

// 签到截止后，后端定时任务会把预约置为超时并扣分，几秒后同步一次
const scheduled = new Set<number>()
watch(now, () => {
  for (const b of bookings.items) {
    if (phaseOf(b, now.value) === 'overdue' && !scheduled.has(b.id)) {
      scheduled.add(b.id)
      setTimeout(() => {
        void bookings.refresh().catch(() => {})
        auth.refreshAccountSoon()
      }, 7000)
    }
  }
})

const row = (b: Booking) => ({ seat: catalog.byId.get(b.seatId), phase: phaseOf(b, now.value) })
const steps = computed(() => (detail.value ? timeline(detail.value, now.value) : []))
const stepTime = (at: number | null) => (at == null ? '' : fmtHMS(at))
const goMap = (b: Booking) => router.push({ path: '/booking', query: { seat: String(b.seatId) } })
</script>

<template>
  <div class="page">
    <header class="page-head">
      <div>
        <h1>我的预约</h1>
        <p>到点签到入座，离开时点击离座；超时未签到会自动释放座位并扣信用分。</p>
      </div>
      <div class="actions">
        <n-button secondary :loading="bookings.loading" @click="bookings.refresh().catch(() => {})">刷新</n-button>
        <n-button type="primary" @click="router.push('/booking')">去选座</n-button>
      </div>
    </header>

    <StateBlock :loading="!bookings.loaded && bookings.loading" :error="!bookings.loaded ? bookings.error : null" @retry="bookings.refresh()">
      <BookingCard
        v-if="featured"
        class="featured"
        big
        :booking="featured"
        :now="now"
        :busy="busy === featured.id"
        @check-in="checkIn(featured)"
        @cancel="cancel(featured)"
        @leave="leave(featured)"
        @detail="detailId = featured.id"
      />

      <div class="filters">
        <button v-for="f in filters" :key="f.key" class="chip" :class="{ on: filter === f.key }" @click="filter = f.key">
          {{ f.label }} <span class="num">{{ counts[f.key] }}</span>
        </button>
      </div>

      <div v-if="rows.length" class="list panel">
        <div class="thead"><span>座位</span><span>时段</span><span>状态</span><span>签到截止</span><span /></div>
        <div v-for="b in rows" :key="b.id" class="tr" @click="detailId = b.id">
          <span class="seat">
            <b class="num">{{ row(b).seat?.seatCode ?? `#${b.seatId}` }}</b>
            <small v-if="row(b).seat">{{ row(b).seat!.building }} {{ row(b).seat!.floorName }} · {{ row(b).seat!.room }} 室</small>
          </span>
          <span class="num">{{ fmtSlotFull(b.slot, now) }}</span>
          <span><span class="tag" :class="PHASE_TONE[row(b).phase]"><i />{{ PHASE_TEXT[row(b).phase] }}</span></span>
          <span class="num muted">{{ ['RESERVED', 'EXPIRED'].includes(b.state) ? fmtHMS(b.deadline) : '—' }}</span>
          <span class="ops" @click.stop>
            <n-button v-if="canCheckIn(b, now)" size="small" type="primary" :loading="busy === b.id" @click="checkIn(b)">签到</n-button>
            <n-button v-if="canLeave(b)" size="small" type="primary" :loading="busy === b.id" @click="leave(b)">离座</n-button>
            <n-button v-if="canCancel(b, now)" size="small" secondary :disabled="busy === b.id" @click="cancel(b)">取消</n-button>
          </span>
        </div>
      </div>
      <div v-else-if="!featured" class="empty">
        <b>还没有预约记录</b>
        去选座页挑一个喜欢的座位吧。
      </div>
      <div v-else-if="filter !== 'all'" class="empty"><b>没有符合条件的记录</b></div>

      <div v-if="bookings.hasMore" class="more">
        <n-button secondary :loading="bookings.loading" @click="bookings.loadMore()">加载更早的记录（已加载 {{ bookings.items.length }} / {{ bookings.total }}）</n-button>
      </div>
    </StateBlock>

    <n-drawer :show="!!detail" :width="420" @update:show="(v: boolean) => !v && (detailId = null)">
      <n-drawer-content v-if="detail" :title="`预约 #${detail.id}`" closable>
        <div class="d-seat">
          <div class="num d-code">{{ detailSeat?.seatCode ?? `座位 #${detail.seatId}` }}</div>
          <div v-if="detailSeat" class="muted">
            {{ detailSeat.building }} {{ detailSeat.floorName }} · {{ detailSeat.room }} 室 · {{ Number(detailSeat.label) }} 号座 · {{ SEAT_TYPE_TEXT[detailSeat.type] }}
          </div>
        </div>
        <div class="section-label">时段</div>
        <div class="num d-time">{{ fmtSlotFull(detail.slot, now) }}</div>

        <div class="section-label" style="margin-top: 22px">进度</div>
        <ol class="tl">
          <li v-for="s in steps" :key="s.key" :class="[s.tone, { done: s.done }]">
            <i />
            <span>{{ s.label }}</span>
            <small class="num">{{ stepTime(s.at) }}</small>
          </li>
        </ol>

        <div class="d-actions">
          <n-button v-if="canCheckIn(detail, now)" type="primary" :loading="busy === detail.id" @click="checkIn(detail)">立即签到</n-button>
          <n-button v-if="canLeave(detail)" type="primary" :loading="busy === detail.id" @click="leave(detail)">离座</n-button>
          <n-button v-if="canCancel(detail, now)" secondary @click="cancel(detail)">取消预约</n-button>
          <n-button secondary @click="goMap(detail)">在地图中查看座位</n-button>
        </div>
      </n-drawer-content>
    </n-drawer>
  </div>
</template>

<style scoped>
.featured {
  margin-bottom: 22px;
}
.filters {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.filters .num {
  margin-left: 4px;
  opacity: 0.7;
}
.list {
  overflow: hidden;
}
.thead,
.tr {
  display: grid;
  grid-template-columns: 1.5fr 1.6fr 1fr 0.9fr 150px;
  gap: 12px;
  align-items: center;
  padding: 0 22px;
}
.thead {
  height: 42px;
  font-size: 12px;
  color: var(--muted);
  background: #1a1e24;
  border-bottom: 1px solid var(--line);
}
.tr {
  min-height: 62px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
  font-size: 13px;
}
.tr:last-child {
  border-bottom: 0;
}
.tr:hover {
  background: var(--panel-2);
}
.seat b {
  display: block;
  color: var(--gold-soft);
}
.seat small {
  color: var(--muted);
  font-size: 11.5px;
}
.ops {
  display: flex;
  gap: 6px;
  justify-content: flex-end;
}
.more {
  display: flex;
  justify-content: center;
  margin-top: 18px;
}
.d-seat {
  padding: 14px 16px;
  background: var(--panel-3);
  border-radius: var(--radius);
  margin-bottom: 20px;
  font-size: 12.5px;
}
.d-code {
  font-size: 20px;
  font-weight: 800;
  color: var(--gold-soft);
}
.d-time {
  font-size: 16px;
  font-weight: 700;
}
.tl {
  list-style: none;
  margin: 0;
  padding: 0 0 0 4px;
  display: grid;
  gap: 0;
}
.tl li {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 0 9px 22px;
  color: var(--muted);
  font-size: 13px;
  border-left: 2px solid var(--line-2);
}
.tl li i {
  position: absolute;
  left: -6px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--line-3);
}
.tl li.done {
  color: var(--text);
}
.tl li.done.green i {
  background: var(--free);
}
.tl li.done.blue i {
  background: var(--mine);
}
.tl li.done.orange i {
  background: var(--repair);
}
.tl li.done.red i {
  background: var(--occupied);
}
.tl li.done.gray i {
  background: #8e96a2;
}
.tl small {
  margin-left: auto;
  color: var(--faint);
}
.d-actions {
  margin-top: 26px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
