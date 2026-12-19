<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { reservationApi, seatAdminApi } from '@/api'
import type { Seat } from '@/api/types'
import { messageOf } from '@/api/errors'
import { useCatalogStore } from '@/stores/catalog'
import { useNow } from '@/composables/useNow'
import { usePolling } from '@/composables/usePolling'
import { LAYOUT_LABEL, type RoomModel } from '@/utils/building'
import { SEAT_TYPE_TEXT, STATE_META, type SeatVisual, type VisualState } from '@/utils/seatState'
import { clockLabel } from '@/utils/slots'
import { floorToHour } from '@/utils/time'
import { dialog, message } from '@/ui/discrete'
import SeatStage, { type SeatTip } from '@/components/seat/SeatStage.vue'
import StateBlock from '@/components/common/StateBlock.vue'

const catalog = useCatalogStore()
const now = useNow()
const route = useRoute()

const view = ref<'map' | 'list'>('map')
const buildingName = ref('')
const floorName = ref('')
const mode = ref<'2d' | '3d'>('2d')
const activeRoomId = ref<number | null>(null)
const picked = ref<Set<number>>(new Set())
const reason = ref('')
const busy = ref(false)
const occupiedNow = ref<Set<number>>(new Set())
const stage = ref<InstanceType<typeof SeatStage>>()

const building = computed(() => catalog.buildings.find((b) => b.name === buildingName.value) ?? catalog.buildings[0])
const floor = computed(() => building.value?.floors.find((f) => f.name === floorName.value) ?? building.value?.floors[0])

async function init() {
  await catalog.load(true).catch(() => {})
  const seat = route.query.seat ? catalog.byId.get(Number(route.query.seat)) : undefined
  buildingName.value = seat?.building ?? catalog.buildings[0]?.name ?? ''
  floorName.value = seat?.floorName ?? building.value?.floors[0]?.name ?? ''
  if (seat) {
    activeRoomId.value = seat.roomId
    picked.value = new Set([seat.id])
  }
  await loadOcc()
}
async function loadOcc() {
  try {
    occupiedNow.value = new Set(await reservationApi.occupancy(floorToHour(now.value)))
  } catch {
    /* 当前占用只是辅助信息 */
  }
}
onMounted(init)
usePolling(async () => {
  await Promise.all([catalog.load(true), loadOcc()])
}, 30_000)
watch(buildingName, () => {
  floorName.value = building.value?.floors[0]?.name ?? ''
  activeRoomId.value = null
  picked.value = new Set()
})

const stateOf = (s: Seat): VisualState => {
  if (picked.value.has(s.id)) return 'selected'
  if (!s.roomEnabled) return 'closed'
  if (s.status === 'MAINTENANCE') return 'maintenance'
  return occupiedNow.value.has(s.id) ? 'occupied' : 'free'
}
const visuals = computed(() => {
  const m = new Map<number, SeatVisual>()
  for (const s of building.value?.seats ?? []) m.set(s.id, { state: stateOf(s) })
  return m
})

function tipFor(s: Seat): SeatTip {
  return {
    title: `${s.seatCode} · ${s.room} 室 ${Number(s.label)} 号`,
    lines: [
      !s.roomEnabled ? '所在自习室未开放' : s.status === 'MAINTENANCE' ? `保修中：${s.statusReason || '未填写原因'}` : occupiedNow.value.has(s.id) ? '当前时段已被预约' : '正常 · 当前空闲',
      SEAT_TYPE_TEXT[s.type]
    ]
  }
}

const onSeat = (s: Seat) => {
  const next = new Set(picked.value)
  next.has(s.id) ? next.delete(s.id) : next.add(s.id)
  picked.value = next
  activeRoomId.value = s.roomId
}
const pickedSeats = computed(() => [...picked.value].map((id) => catalog.byId.get(id)).filter((s): s is Seat => !!s))
const toFix = computed(() => pickedSeats.value.filter((s) => s.status !== 'MAINTENANCE'))
const toRestore = computed(() => pickedSeats.value.filter((s) => s.status === 'MAINTENANCE'))

function pickRoom(r: RoomModel) {
  activeRoomId.value = r.id
  if (mode.value === '2d') stage.value?.focusRoom(r)
}
const pickAll = (seats: Seat[]) => (picked.value = new Set([...picked.value, ...seats.map((s) => s.id)]))
const roomCount = (r: RoomModel) => ({ bad: r.seats.filter((s) => s.status === 'MAINTENANCE').length })

async function pool<T>(items: T[], n: number, fn: (x: T) => Promise<void>) {
  let i = 0
  await Promise.all(
    Array.from({ length: Math.min(n, items.length) }, async () => {
      while (i < items.length) await fn(items[i++])
    })
  )
}

async function apply(enabled: boolean, seats: Seat[]) {
  if (!seats.length) return
  const run = async () => {
    busy.value = true
    const failed: string[] = []
    await pool(seats, 4, async (s) => {
      try {
        await seatAdminApi.setMaintenance(s.id, enabled, reason.value.trim())
      } catch (e) {
        failed.push(`${s.seatCode}：${messageOf(e)}`)
      }
    })
    await catalog.reloadAfterChange().catch(() => {})
    busy.value = false
    if (failed.length) message.error(`${seats.length - failed.length} 个成功，${failed.length} 个失败：${failed[0]}`)
    else message.success(enabled ? `已将 ${seats.length} 个座位标记为保修中` : `已恢复 ${seats.length} 个座位`)
    picked.value = new Set()
    if (!failed.length) reason.value = ''
  }
  dialog.warning({
    title: enabled ? `将 ${seats.length} 个座位标记为保修中？` : `恢复 ${seats.length} 个座位？`,
    content: enabled
      ? '保修中的座位将无法被新预约。已经存在的预约不会被取消，如需处理请联系对应学生。'
      : '恢复后座位会立即重新开放预约。',
    positiveText: '确认',
    negativeText: '取消',
    onPositiveClick: run
  })
}

/* ───────── 列表视图 ───────── */
const kw = ref('')
const stFilter = ref<'all' | 'ok' | 'bad'>('all')
const lb = ref<string | null>(null)
const page = ref(1)
const size = ref(20)
const filtered = computed(() => {
  const k = kw.value.trim().toLowerCase()
  return catalog.seats.filter(
    (s) =>
      (!lb.value || s.building === lb.value) &&
      (stFilter.value === 'all' || (stFilter.value === 'bad') === (s.status === 'MAINTENANCE')) &&
      (!k || s.seatCode.toLowerCase().includes(k) || s.room.includes(k) || (s.statusReason ?? '').toLowerCase().includes(k))
  )
})
const rows = computed(() => filtered.value.slice((page.value - 1) * size.value, page.value * size.value))
watch([kw, stFilter, lb, size], () => (page.value = 1))

const quick = ref<Seat | null>(null)
const quickReason = ref('')
async function quickApply(enabled: boolean) {
  const s = quick.value
  if (!s) return
  busy.value = true
  try {
    await seatAdminApi.setMaintenance(s.id, enabled, quickReason.value.trim())
    await catalog.reloadAfterChange()
    message.success(enabled ? `${s.seatCode} 已标记为保修中` : `${s.seatCode} 已恢复`)
    quick.value = null
  } catch (e) {
    message.error(messageOf(e))
  } finally {
    busy.value = false
  }
}
function openQuick(s: Seat) {
  quick.value = s
  quickReason.value = s.statusReason ?? ''
}
</script>

<template>
  <StateBlock v-if="!building" :loading="catalog.loading" :error="catalog.error" @retry="init" />

  <div v-else-if="view === 'map'" class="main">
    <SeatStage
      ref="stage"
      v-model:floor="floorName"
      v-model:mode="mode"
      :building="building"
      :visuals="visuals"
      :active-room-id="activeRoomId"
      :title="`${building.name} · ${floor?.name}`"
      :subtitle="`点击座位加入选择，可多选后统一标记保修或恢复`"
      :tip-for="tipFor"
      badge-color="#e69a4a"
      :floor-badge="(n: string) => `${building.floors.find((f) => f.name === n)!.seats.filter((s) => s.status === 'MAINTENANCE').length} 修`"
      :legend="(['free', 'occupied', 'maintenance', 'closed', 'selected'] as const).map((k) => ({ label: k === 'occupied' ? '当前时段已预约' : STATE_META[k].label, color: STATE_META[k].color }))"
      @seat-click="onSeat"
      @room-click="(r: RoomModel) => (activeRoomId = r.id)"
    >
      <template #tools>
        <button class="tool" @click="picked = new Set()">× &nbsp;清除选择</button>
        <button class="tool" @click="pickAll(floor?.seats.filter((s) => s.status === 'MAINTENANCE') ?? [])">选中本层保修座位</button>
      </template>
    </SeatStage>

    <aside class="side">
      <div class="side-scroll">
        <div class="title">
          <h2>座位管理</h2>
          <div class="vs"><button class="on">平面图</button><button @click="view = 'list'">列表</button></div>
        </div>
        <div v-if="catalog.buildings.length > 1" class="seg">
          <button v-for="b in catalog.buildings" :key="b.name" :class="{ on: b.name === building.name }" @click="buildingName = b.name">{{ b.name }}</button>
        </div>

        <div class="section-label"><span>{{ floor?.name }} 自习室</span><span class="muted num">{{ catalog.maintenance.length }} 个保修中（全部）</span></div>
        <div class="zone-list">
          <button v-for="r in floor?.rooms" :key="r.id" class="zone" :class="{ selected: r.id === activeRoomId }" @click="pickRoom(r)">
            <i class="zone-color" :style="{ background: r.accent }" />
            <div class="zone-main">
              <div class="zone-name">{{ r.room }} · {{ LAYOUT_LABEL[r.layout] }}</div>
              <div class="zone-sub">{{ r.enabled ? `${clockLabel(r.openTime)}–${clockLabel(r.closeTime)} · ${r.seats.length} 座` : '暂未开放' }}</div>
            </div>
            <span v-if="roomCount(r).bad" class="tag orange">{{ roomCount(r).bad }} 修</span>
            <button class="all" title="选中整个房间" @click.stop="pickAll(r.seats)">全选</button>
          </button>
        </div>

        <div class="section-label gap"><span>已选座位</span><span class="num">{{ picked.size }}</span></div>
        <div v-if="!picked.size" class="empty"><b>还没有选中座位</b>在地图上点击座位，或使用左下角的快捷选择。</div>
        <div v-else class="sel">
          <span v-for="s in pickedSeats" :key="s.id" class="tag" :class="s.status === 'MAINTENANCE' ? 'orange' : 'gray'">
            {{ s.seatCode }}
            <button aria-label="移除" @click="onSeat(s)">×</button>
          </span>
        </div>

        <template v-if="picked.size">
          <div class="section-label gap"><span>保修原因（可选，最多 255 字）</span></div>
          <n-input v-model:value="reason" type="textarea" :maxlength="255" show-count :autosize="{ minRows: 2, maxRows: 4 }" placeholder="例如：椅子损坏、插座无电" />
        </template>
      </div>

      <div class="summary-bottom">
        <button class="btn-gold" :disabled="!toFix.length || busy" @click="apply(true, toFix)">标记 {{ toFix.length }} 个座位为保修中</button>
        <n-button class="restore" block secondary :disabled="!toRestore.length || busy" @click="apply(false, toRestore)">恢复 {{ toRestore.length }} 个保修座位</n-button>
        <div class="fine">保修只阻止新的预约，已有预约不会被取消。</div>
      </div>
    </aside>
  </div>

  <div v-else class="page">
    <header class="page-head">
      <div>
        <h1>座位管理</h1>
        <p>共 {{ catalog.seats.length }} 个座位，其中保修中 {{ catalog.maintenance.length }} 个。</p>
      </div>
      <div class="actions">
        <div class="vs big"><button @click="view = 'map'">平面图</button><button class="on">列表</button></div>
      </div>
    </header>

    <div class="toolbar panel">
      <n-input v-model:value="kw" clearable placeholder="搜索座位编号、房间号或保修原因" style="width: 300px" />
      <div class="chips">
        <button class="chip" :class="{ on: !lb }" @click="lb = null">全部楼栋</button>
        <button v-for="b in catalog.buildings" :key="b.name" class="chip" :class="{ on: lb === b.name }" @click="lb = b.name">{{ b.name }}</button>
      </div>
      <div class="chips">
        <button class="chip" :class="{ on: stFilter === 'all' }" @click="stFilter = 'all'">全部状态</button>
        <button class="chip" :class="{ on: stFilter === 'ok' }" @click="stFilter = 'ok'">正常</button>
        <button class="chip" :class="{ on: stFilter === 'bad' }" @click="stFilter = 'bad'">保修中</button>
      </div>
    </div>

    <section class="panel">
      <table class="tbl">
        <thead><tr><th>座位编号</th><th>位置</th><th>类型</th><th>状态</th><th>保修原因</th><th /></tr></thead>
        <tbody>
          <tr v-for="s in rows" :key="s.id">
            <td class="num gold">{{ s.seatCode }}</td>
            <td>{{ s.building }} {{ s.floorName }} · {{ s.room }} 室 {{ Number(s.label) }} 号</td>
            <td>{{ SEAT_TYPE_TEXT[s.type] }}</td>
            <td>
              <span v-if="!s.roomEnabled" class="tag gray">未开放</span>
              <span v-else-if="s.status === 'MAINTENANCE'" class="tag orange"><i />保修中</span>
              <span v-else class="tag green"><i />正常</span>
            </td>
            <td class="muted">{{ s.status === 'MAINTENANCE' ? s.statusReason || '—' : '' }}</td>
            <td class="ops">
              <n-button size="small" secondary @click="openQuick(s)">{{ s.status === 'MAINTENANCE' ? '修改 / 恢复' : '标记保修' }}</n-button>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="!rows.length" class="empty m"><b>没有符合条件的座位</b></div>
      <div class="pager"><n-pagination v-model:page="page" v-model:page-size="size" :item-count="filtered.length" :page-sizes="[20, 50, 100]" show-size-picker /></div>
    </section>

    <n-modal :show="!!quick" @update:show="(v: boolean) => !v && (quick = null)">
      <div v-if="quick" class="dlg panel">
        <h2>{{ quick.seatCode }}</h2>
        <p class="muted">{{ quick.building }} {{ quick.floorName }} · {{ quick.room }} 室 {{ Number(quick.label) }} 号</p>
        <div class="section-label">保修原因（可选）</div>
        <n-input v-model:value="quickReason" type="textarea" :maxlength="255" show-count :autosize="{ minRows: 2, maxRows: 4 }" />
        <div class="dact">
          <n-button @click="quick = null">取消</n-button>
          <n-button v-if="quick.status === 'MAINTENANCE'" secondary :loading="busy" @click="quickApply(false)">恢复使用</n-button>
          <n-button type="primary" :loading="busy" @click="quickApply(true)">{{ quick.status === 'MAINTENANCE' ? '更新原因' : '标记为保修中' }}</n-button>
        </div>
        <p class="fine">保修只阻止新的预约，已有预约不会被取消。</p>
      </div>
    </n-modal>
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
  margin-bottom: 18px;
}
.title h2 {
  font: 700 16px var(--font-display);
  margin: 0;
}
.vs {
  display: flex;
  padding: 3px;
  background: #11151a;
  border: 1px solid #2f353e;
  border-radius: 9px;
}
.vs button {
  padding: 5px 12px;
  border-radius: 6px;
  color: #9ba2ad;
  font-size: 12px;
}
.vs button.on {
  background: #333a43;
  color: #fff;
}
.vs.big button {
  padding: 7px 18px;
  font-size: 13px;
}
.seg {
  display: flex;
  padding: 3px;
  background: #11151a;
  border: 1px solid #2f353e;
  border-radius: 10px;
  margin-bottom: 20px;
}
.seg button {
  flex: 1;
  padding: 8px 0;
  border-radius: 7px;
  color: #9ba2ad;
  font-size: 12.5px;
}
.seg button.on {
  background: #333a43;
  color: #fff;
}
.section-label.gap {
  margin-top: 24px;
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
  border: 1px solid #303640;
  background: var(--panel-2);
  border-radius: 10px;
  text-align: left;
}
.zone:hover {
  border-color: #4a525e;
}
.zone.selected {
  border-color: #b89b65;
  background: #28251f;
}
.zone-color {
  width: 9px;
  height: 9px;
  border-radius: 3px;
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
.all {
  font-size: 11px;
  color: var(--gold);
  padding: 3px 8px;
  border: 1px solid var(--line-2);
  border-radius: 6px;
}
.sel {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.sel .tag button {
  color: inherit;
  opacity: 0.7;
  font-size: 14px;
  line-height: 1;
}
.summary-bottom {
  border-top: 1px solid var(--line);
  padding: 16px 22px 20px;
  background: #15181d;
  display: grid;
  gap: 10px;
}
.restore {
  height: 40px;
}
.fine {
  font-size: 11px;
  color: #777f8a;
  text-align: center;
  margin: 0;
}
.toolbar {
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 12px 16px;
  margin-bottom: 14px;
}
.chips {
  display: flex;
  gap: 6px;
}
.tbl {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.tbl th {
  text-align: left;
  padding: 11px 22px;
  font-size: 12px;
  color: var(--muted);
  background: #1a1e24;
  border-bottom: 1px solid var(--line);
}
.tbl td {
  padding: 10px 22px;
  border-bottom: 1px solid var(--line);
}
.ops {
  text-align: right;
}
.empty.m {
  margin: 20px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 22px;
}
.dlg {
  width: 440px;
  padding: 24px 26px;
  box-shadow: var(--shadow-pop);
}
.dlg h2 {
  margin: 0;
  font: 800 20px var(--font-display);
  color: var(--gold-soft);
}
.dlg p.muted {
  margin: 2px 0 18px;
  font-size: 13px;
}
.dact {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 18px;
}
</style>
