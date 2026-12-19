<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { Seat } from '@/api/types'
import { useCatalogStore } from '@/stores/catalog'
import { useBookingStore } from '@/stores/bookings'
import { useAuthStore } from '@/stores/auth'
import { useNow } from '@/composables/useNow'
import { useOccupancy } from '@/composables/useOccupancy'
import { usePolling } from '@/composables/usePolling'
import { LAYOUT_LABEL, type BuildingModel, type RoomModel } from '@/utils/building'
import { SEAT_TYPE_TEXT, STATE_META, hasPower, type SeatVisual, type VisualState } from '@/utils/seatState'
import { bookable, clockLabel, isOpenAt, seatBlock } from '@/utils/slots'
import { fmtHM, fmtHMS, floorToHour, HOUR } from '@/utils/time'
import { message } from '@/ui/discrete'
import { animateSwitch } from '@/composables/useEntrance'
import SeatStage, { type SeatTip } from '@/components/seat/SeatStage.vue'
import SlotPicker, { type SlotState } from '@/components/booking/SlotPicker.vue'
import ConfirmBooking from '@/components/booking/ConfirmBooking.vue'
import StateBlock from '@/components/common/StateBlock.vue'

const MAX_SLOTS = 8 // 界面上限，后端没有限制，避免一次误选几十个时段

const route = useRoute()
const catalog = useCatalogStore()
const bookings = useBookingStore()
const auth = useAuthStore()
const now = useNow()
const occ = useOccupancy()

const buildingName = ref('')
const floorName = ref('')
const mode = ref<'2d' | '3d'>('2d')
const activeRoomId = ref<number | null>(null)
const filter = ref<'all' | 'free' | 'power'>('all')
const slots = ref<number[]>([])
const seatId = ref<number | null>(null)
const showConfirm = ref(false)
const stage = ref<InstanceType<typeof SeatStage>>()
const syncedAt = ref(0)

/* ───────── 数据准备 ───────── */
const building = computed<BuildingModel | undefined>(() => catalog.buildings.find((b) => b.name === buildingName.value) ?? catalog.buildings[0])
const floor = computed(() => building.value?.floors.find((f) => f.name === floorName.value) ?? building.value?.floors[0])

const hourNow = computed(() => floorToHour(now.value))
const allSlots = computed(() => Array.from({ length: 169 }, (_, i) => hourNow.value + i * HOUR))

function slotState(slot: number): SlotState {
  if (!building.value?.rooms.some((r) => r.enabled && isOpenAt(r, slot))) return { disabled: '不在开放时间', hidden: true }
  if (bookings.activeBySlot.has(slot)) return { disabled: '这个时段你已经有预约了', booked: true }
  if (!bookable(slot, now.value)) return { disabled: '该时段已结束' }
  return { disabled: null }
}

async function init() {
  try {
    await catalog.load()
  } catch {
    return
  }
  const q = route.query
  const seat = q.seat ? catalog.byId.get(Number(q.seat)) : undefined
  buildingName.value = seat?.building ?? (typeof q.building === 'string' ? q.building : '') ?? ''
  if (!catalog.buildings.some((b) => b.name === buildingName.value)) buildingName.value = catalog.buildings[0]?.name ?? ''
  const b = building.value
  if (!b) return
  floorName.value = seat?.floorName ?? (typeof q.floor === 'string' && b.floors.some((f) => f.name === q.floor) ? q.floor : b.floors[0].name)
  if (seat) activeRoomId.value = seat.roomId
  // 默认选中最近的一个可预约时段
  const first = allSlots.value.find((s) => slotState(s).disabled === null)
  if (first) slots.value = [first]
}
onMounted(() => {
  void init()
  void bookings.refresh().catch(() => {})
})

// 已过期/已被预约的时段自动移出选择
watch([allSlots, () => bookings.activeBySlot], () => {
  const valid = slots.value.filter((s) => allSlots.value.includes(s) && slotState(s).disabled === null)
  if (valid.length !== slots.value.length) slots.value = valid
})

watch(
  slots,
  (s) => {
    if (s.length) void occ.ensure(s)
  },
  { deep: true }
)
usePolling(
  async () => {
    await Promise.all([occ.ensure(slots.value, true), catalog.load(true)])
    syncedAt.value = Math.floor(Date.now() / 1000)
  },
  30_000
)
watch(() => occ.cache.size, () => (syncedAt.value ||= Math.floor(Date.now() / 1000)))

function switchBuilding(name: string) {
  buildingName.value = name
  const b = building.value!
  floorName.value = b.floors[0].name
  activeRoomId.value = null
  seatId.value = null
  // 切换楼栋后，被新楼栋隐藏的时段要移除
  slots.value = slots.value.filter((s) => slotState(s).disabled === null)
  animateSwitch((stage.value as unknown as { $el?: HTMLElement } | undefined)?.$el ?? null)
}
watch(floorName, () => (activeRoomId.value = null))

/* ───────── 座位状态 ───────── */
const mineSeats = computed(() => {
  const set = new Set<number>()
  for (const s of slots.value) {
    const b = bookings.activeBySlot.get(s)
    if (b) set.add(b.seatId)
  }
  return set
})
const occupied = computed(() => occ.union(slots.value))

/** 座位在所选时段不能预约的原因（null 表示可约） */
function unavailable(seat: Seat): string | null {
  const blk = seatBlock(seat)
  if (blk === 'room-disabled') return '该自习室暂未开放'
  if (blk === 'maintenance') return seat.statusReason ? `保修中：${seat.statusReason}` : '保修中，暂不可预约'
  const closed = slots.value.find((s) => !isOpenAt(seat, s))
  if (closed != null) return `${seat.room} 室在 ${fmtHM(closed)} 不开放（开放 ${clockLabel(seat.openTime)}–${clockLabel(seat.closeTime)}）`
  if (mineSeats.value.has(seat.id)) return '这是你已预约的座位'
  if (occupied.value.has(seat.id)) return '该座位在所选时段已被预约'
  return null
}

function stateOf(seat: Seat): VisualState {
  const blk = seatBlock(seat)
  if (blk === 'maintenance') return 'maintenance'
  if (blk === 'room-disabled') return 'closed'
  if (slots.value.some((s) => !isOpenAt(seat, s))) return 'closed'
  if (mineSeats.value.has(seat.id)) return 'mine'
  if (occupied.value.has(seat.id)) return 'occupied'
  return 'free'
}

const visuals = computed(() => {
  const m = new Map<number, SeatVisual>()
  for (const seat of building.value?.seats ?? []) {
    let state = stateOf(seat)
    if (seat.id === seatId.value && state === 'free') state = 'selected'
    const dim =
      state !== 'selected' &&
      ((filter.value === 'free' && state !== 'free') || (filter.value === 'power' && !hasPower(seat)))
    m.set(seat.id, { state, dim })
  }
  return m
})

const seat = computed(() => (seatId.value != null ? catalog.byId.get(seatId.value) : undefined))
const seatProblem = computed(() => (seat.value ? unavailable(seat.value) : null))
// 已选座位因刷新变得不可约时，自动取消选择
watch(seatProblem, (p) => {
  if (p && seat.value) {
    message.warning(`${seat.value.seatCode}：${p}，请重新选择`)
    seatId.value = null
  }
})

function tipFor(s: Seat): SeatTip {
  const st = visuals.value.get(s.id)?.state ?? 'free'
  const why = st === 'free' || st === 'selected' ? null : unavailable(s)
  return {
    title: `${s.seatCode} · ${s.room} 室 ${Number(s.label)} 号`,
    lines: [STATE_META[st].label + (why && st !== 'occupied' ? `（${why.replace(/^保修中：/, '')}）` : ''), hasPower(s) ? '带插座' : SEAT_TYPE_TEXT[s.type]]
  }
}

function onSeat(s: Seat) {
  if (!slots.value.length) return message.info('请先选择时段')
  if (s.id === seatId.value) return void (seatId.value = null)
  const why = unavailable(s)
  if (why) return void message.warning(why)
  seatId.value = s.id
  activeRoomId.value = s.roomId
}
function onRoom(r: RoomModel) {
  activeRoomId.value = r.id
}
function pickRoom(r: RoomModel) {
  activeRoomId.value = r.id
  if (mode.value === '2d') stage.value?.focusRoom(r)
}

/* ───────── 统计 ───────── */
function countOf(seats: Seat[]) {
  const c = { free: 0, occupied: 0, maintenance: 0, closed: 0 }
  for (const s of seats) {
    const st = stateOf(s)
    if (st === 'free') c.free++
    else if (st === 'occupied' || st === 'mine') c.occupied++
    else if (st === 'maintenance') c.maintenance++
    else c.closed++
  }
  return c
}
const floorCount = computed(() => countOf(floor.value?.seats ?? []))
const floorBadge = (name: string) => `${countOf(building.value?.floors.find((f) => f.name === name)?.seats ?? []).free} 空`
const roomRows = computed(() =>
  (floor.value?.rooms ?? []).map((r) => ({ room: r, c: countOf(r.seats) }))
)
const bar = computed(() => {
  const c = floorCount.value
  const n = Math.max(1, c.free + c.occupied + c.maintenance + c.closed)
  return [
    { k: 'free', n: c.free, color: STATE_META.free.color, label: '空闲' },
    { k: 'occupied', n: c.occupied, color: STATE_META.occupied.color, label: '已被预约' },
    { k: 'maintenance', n: c.maintenance, color: STATE_META.maintenance.color, label: '保修中' },
    { k: 'closed', n: c.closed, color: STATE_META.closed.color, label: '不可用' }
  ].map((x) => ({ ...x, w: (x.n / n) * 100 }))
})

function quickPick() {
  if (!slots.value.length) return void message.info('请先选择时段')
  const inFloor = (floor.value?.seats ?? []).filter((s) => !unavailable(s) && (filter.value !== 'power' || hasPower(s)))
  const inRoom = inFloor.filter((s) => s.roomId === activeRoomId.value)
  const pool = inRoom.length ? inRoom : inFloor
  if (!pool.length) return void message.warning('这一层在所选时段没有符合条件的空座，换个楼层或时段试试')
  onSeat(pool[Math.floor(Math.random() * pool.length)])
}

/* ───────── 提交 ───────── */
const blocker = computed(() => {
  if (auth.account?.blocked) return '账号已被拉黑，暂时不能预约'
  if (!slots.value.length) return '请先选择时段'
  if (!seat.value) return '请在地图上选择座位'
  return ''
})

async function onDone() {
  const done = new Set(bookings.items.filter((b) => b.state === 'RESERVED').map((b) => b.slot))
  slots.value = slots.value.filter((s) => !done.has(s))
  seatId.value = null
  await occ.ensure(slots.value, true)
}

const syncText = computed(() => (syncedAt.value ? `刷新于 ${fmtHMS(syncedAt.value)}` : '实时座位'))
async function refreshNow() {
  await Promise.all([occ.ensure(slots.value, true), catalog.load(true)]).catch(() => message.error('刷新失败，请稍后重试'))
  syncedAt.value = Math.floor(Date.now() / 1000)
}
const progress = computed(() => ((slots.value.length ? 1 : 0) + (seat.value ? 1 : 0)) / 2 * 100)
</script>

<template>
  <StateBlock v-if="!building" :loading="catalog.loading" :error="catalog.error" :empty="!catalog.loading && !catalog.error" empty-title="暂无座位数据" empty-text="座位目录为空，请联系管理员导入自习室数据。" @retry="init" />

  <div v-else class="main">
    <SeatStage
      ref="stage"
      v-model:floor="floorName"
      v-model:mode="mode"
      :building="building"
      :visuals="visuals"
      :active-room-id="activeRoomId"
      :title="`${building.name} · ${floor?.name}`"
      :subtitle="`${floor?.rooms.length} 间自习室 · ${floor?.seats.length} 个座位 · 空闲 ${floorCount.free}`"
      :tip-for="tipFor"
      :floor-badge="floorBadge"
      @seat-click="onSeat"
      @room-click="onRoom"
    >
      <template #tools>
        <div v-if="catalog.buildings.length > 1" class="seg">
          <button v-for="b in catalog.buildings" :key="b.name" :class="{ on: b.name === building.name }" @click="switchBuilding(b.name)">
            {{ b.name }}
          </button>
        </div>
        <button class="tool" @click="seatId = null">× &nbsp;清除选择</button>
        <button class="tool" @click="quickPick">✧ &nbsp;帮我挑一个空位</button>
      </template>
    </SeatStage>

    <aside class="side">
      <div class="side-scroll">
        <div class="title">
          <h2>预约座位</h2>
          <button class="pill" :class="{ warn: occ.failed.value }" title="点击刷新" @click="refreshNow">
            {{ occ.failed.value ? '占用状态获取失败' : syncText }} ↻
          </button>
        </div>
        <div class="progress"><i :style="{ width: progress + '%' }" /></div>

        <div class="section-label"><span>① 选择时段</span></div>
        <SlotPicker v-model="slots" :slots="allSlots" :now="now" :state-of="slotState" :max="MAX_SLOTS" @limit="message.warning(`一次最多选择 ${MAX_SLOTS} 个时段`)" />

        <div class="section-label gap"><span>② {{ floor?.name }} 座位概览</span><span class="num muted">共 {{ floor?.seats.length }} 座</span></div>
        <div class="stat-bar"><i v-for="x in bar" :key="x.k" :style="{ width: x.w + '%', background: x.color }" /></div>
        <div class="stat-text">
          <span v-for="x in bar.filter((b) => b.n || b.k !== 'closed')" :key="x.k"><i class="st" :style="{ background: x.color }" />{{ x.label }} <b class="num">{{ x.n }}</b></span>
        </div>
        <div class="chips">
          <button class="chip" :class="{ on: filter === 'all' }" @click="filter = 'all'">全部座位</button>
          <button class="chip" :class="{ on: filter === 'free' }" @click="filter = 'free'">仅看空闲</button>
          <button class="chip" :class="{ on: filter === 'power' }" @click="filter = 'power'">有插座</button>
        </div>

        <div class="zone-list">
          <button v-for="{ room: r, c } in roomRows" :key="r.id" class="zone" :class="{ selected: r.id === activeRoomId }" @click="pickRoom(r)">
            <i class="zone-color" :style="{ background: r.accent }" />
            <div class="zone-main">
              <div class="zone-name">{{ r.room }} · {{ LAYOUT_LABEL[r.layout] }}</div>
              <div class="zone-sub">
                <template v-if="!r.enabled">暂未开放</template>
                <template v-else>{{ clockLabel(r.openTime) }}–{{ clockLabel(r.closeTime) }}<template v-if="r.powerSeats"> · {{ r.powerSeats }} 个插座位</template></template>
              </div>
            </div>
            <div class="zone-free num">{{ c.free }}<small>空闲</small></div>
          </button>
        </div>

        <div class="section-label gap"><span>③ 已选座位</span></div>
        <div v-if="!seat" class="empty"><b>还没有选择座位</b>在地图上点击绿色的空闲座位，详情会显示在这里。</div>
        <div v-else class="picked">
          <div class="p-top">
            <span class="num code">{{ seat.seatCode }}</span>
            <button class="rm" aria-label="取消选择" @click="seatId = null">×</button>
          </div>
          <div class="p-sub">{{ seat.building }} {{ seat.floorName }} · {{ seat.room }} 室 · {{ Number(seat.label) }} 号座</div>
          <div class="p-tags">
            <span class="tag green"><i />空闲</span>
            <span v-if="hasPower(seat)" class="tag gold">带插座</span>
          </div>
        </div>
      </div>

      <div class="summary-bottom">
        <div class="total-line">
          <span>{{ seat ? `${seat.seatCode} · ${slots.length} 个时段` : '座位与时段' }}</span>
          <strong class="num">{{ seat ? 1 : 0 }} / 1</strong>
        </div>
        <button class="btn-gold" :disabled="!!blocker" @click="showConfirm = true">{{ blocker || '确认预约  →' }}</button>
        <div class="fine">确认预约前座位不会为你保留；预约后请按时签到。</div>
      </div>
    </aside>

    <ConfirmBooking v-model:show="showConfirm" :seat="seat ?? null" :slots="slots" :now="now" @done="onDone" />
  </div>
</template>

<style scoped>
.main {
  height: 100%;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) var(--side-w);
}
.side {
  background: var(--panel);
  border-left: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.side-scroll {
  padding: 22px 22px 8px;
  overflow: auto;
  flex: 1;
}
.title {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title h2 {
  font: 700 16px var(--font-display);
  margin: 0;
}
.pill {
  font-size: 11px;
  color: var(--free);
  border: 1px solid var(--green-line);
  background: var(--green-bg);
  padding: 4px 10px;
  border-radius: 20px;
}
.pill.warn {
  color: var(--repair);
  border-color: var(--orange-line);
  background: var(--orange-bg);
}
.progress {
  height: 3px;
  background: var(--line);
  border-radius: 5px;
  margin: 16px 0 18px;
  overflow: hidden;
}
.progress i {
  display: block;
  height: 100%;
  background: var(--gold);
  transition: width 0.25s;
}
.seg {
  display: inline-flex;
  padding: 3px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid var(--line-2);
  border-radius: 9px;
  backdrop-filter: blur(10px);
}
.seg button {
  padding: 7px 14px;
  border-radius: 7px;
  color: var(--muted);
  font-size: 12.5px;
  font-weight: 600;
}
.seg button.on {
  background: var(--panel-3);
  color: var(--gold-deep);
}
.section-label.gap {
  margin-top: 24px;
}
.stat-bar {
  display: flex;
  height: 6px;
  border-radius: 6px;
  overflow: hidden;
  gap: 2px;
  margin-bottom: 9px;
}
.stat-bar i {
  display: block;
  height: 100%;
}
.stat-text {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 11.5px;
  color: var(--muted);
  margin-bottom: 14px;
}
.st {
  display: inline-block;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  margin-right: 5px;
}
.chips {
  display: flex;
  gap: 6px;
  margin-bottom: 14px;
}
.zone-list {
  display: grid;
  gap: 8px;
}
.zone {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  background: var(--panel-2);
  border-radius: 10px;
  text-align: left;
  transition: 0.15s;
}
.zone:hover {
  border-color: var(--line-3);
}
.zone.selected {
  border-color: #b89b65;
  background: var(--gold-bg);
}
.zone-color {
  width: 9px;
  height: 9px;
  border-radius: 3px;
  flex-shrink: 0;
}
.zone-main {
  flex: 1;
  min-width: 0;
}
.zone-name {
  font-size: 12.5px;
  font-weight: 600;
}
.zone-sub {
  font-size: 11px;
  color: #8e96a2;
  margin-top: 2px;
}
.zone-free {
  font-size: 14px;
  font-weight: 700;
  color: var(--gold-soft);
  text-align: right;
}
.zone-free small {
  display: block;
  font-family: var(--font-sans);
  font-size: 10px;
  font-weight: 400;
  color: #8e96a2;
}
.picked {
  padding: 14px 16px;
  background: var(--panel-3);
  border: 1px solid var(--gold-deep);
  border-radius: 10px;
}
.p-top {
  display: flex;
  justify-content: space-between;
}
.code {
  font-size: 18px;
  font-weight: 800;
  color: var(--gold-soft);
}
.rm {
  color: #8e96a2;
  font-size: 18px;
  line-height: 1;
}
.rm:hover {
  color: #fff;
}
.p-sub {
  font-size: 12.5px;
  color: var(--text-2);
  margin: 2px 0 10px;
}
.p-tags {
  display: flex;
  gap: 6px;
}
.summary-bottom {
  border-top: 1px solid var(--line);
  padding: 16px 22px 20px;
  background: var(--panel-2);
}
.total-line {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.total-line span {
  font-size: 12px;
  color: #9ca3ae;
}
.total-line strong {
  font-size: 20px;
}
.fine {
  font-size: 11px;
  color: #777f8a;
  text-align: center;
  margin-top: 10px;
}
</style>
