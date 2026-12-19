<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { statsApi } from '@/api'
import type { Seat, SeatCell } from '@/api/types'
import { messageOf } from '@/api/errors'
import { useCatalogStore } from '@/stores/catalog'
import { useStatsStore } from '@/stores/stats'
import { useNow } from '@/composables/useNow'
import { AXIS, TOOLTIP, esc } from '@/components/charts/echarts'
import ChartBase from '@/components/charts/ChartBase.vue'
import { slotLabeler, trendOption } from '@/components/charts/options'
import SeatStage from '@/components/seat/SeatStage.vue'
import StatTile from '@/components/common/StatTile.vue'
import StateBlock from '@/components/common/StateBlock.vue'
import { heatColor, type SeatVisual } from '@/utils/seatState'
import { peakSlot, pct, rateOf } from '@/utils/stats'
import { DAY, HOUR, ceilToHour, dayStart, fmtHM, fmtMD, fmtSlotFull, fmtYMD, fromCivil, parts } from '@/utils/time'
import { message } from '@/ui/discrete'

const catalog = useCatalogStore()
const stats = useStatsStore()
const router = useRouter()
const now = useNow()

type Preset = 'today' | 'yesterday' | '24h' | '3d' | '7d' | 'custom'
const presets: { key: Preset; label: string }[] = [
  { key: 'today', label: '今天' },
  { key: 'yesterday', label: '昨天' },
  { key: '24h', label: '近 24 小时' },
  { key: '3d', label: '近 3 天' },
  { key: '7d', label: '近 7 天' },
  { key: 'custom', label: '自定义' }
]
const preset = ref<Preset>('today')
const custom = ref<[number, number] | null>(null) // NDatePicker 的毫秒时间戳
const tab = ref<'overview' | 'floor' | 'detail'>('overview')
const buildingName = ref('')
const floorName = ref('')
const mode = ref<'2d' | '3d'>('2d')

const range = computed<{ from: number; to: number } | null>(() => {
  const n = Math.floor(now.value / 600) * 600 // 十分钟取整，避免每秒重算
  const top = ceilToHour(n)
  switch (preset.value) {
    case 'today': {
      const from = dayStart(n)
      return { from, to: Math.max(from + HOUR, top) }
    }
    case 'yesterday': {
      const t = dayStart(n)
      return { from: t - DAY, to: t }
    }
    case '24h':
      return { from: top - DAY, to: top }
    case '3d':
      return { from: top - 3 * DAY, to: top }
    case '7d':
      return { from: top - 7 * DAY, to: top }
    default: {
      if (!custom.value) return null
      // 日期选择器给的是浏览器本地日期，这里只取“年月日”，按上海时区换算
      const d = (ms: number) => new Date(ms)
      const [a, b] = custom.value.map(d)
      const from = fromCivil(a.getFullYear(), a.getMonth() + 1, a.getDate())
      const to = fromCivil(b.getFullYear(), b.getMonth() + 1, b.getDate()) + DAY
      return to > from ? { from, to } : null
    }
  }
})
const rangeError = computed(() => {
  const r = range.value
  if (!r) return preset.value === 'custom' ? '请选择日期范围' : ''
  return r.to - r.from > 7 * DAY ? '时间范围不能超过 7 天' : ''
})
const heavy = computed(() => !!range.value && ((range.value.to - range.value.from) / HOUR) * (catalog.seats.length || 1126) > 60000)
const rangeLabel = computed(() => (range.value ? `${fmtYMD(range.value.from)} ${fmtHM(range.value.from)} — ${fmtYMD(range.value.to)} ${fmtHM(range.value.to)}` : ''))

async function load(force = false) {
  const r = range.value
  if (!r || rangeError.value) return
  try {
    await stats.load(r.from, r.to, force)
  } catch {
    /* 错误展示在 StateBlock 里 */
  }
}
const rangeKey = computed(() => (range.value ? `${range.value.from}-${range.value.to}` : ''))
watch([rangeKey, preset], () => void load())
onMounted(async () => {
  await catalog.load().catch(() => {})
  buildingName.value = catalog.buildings[0]?.name ?? ''
  floorName.value = catalog.buildings[0]?.floors[0]?.name ?? ''
  void load()
})

const m = computed(() => stats.model)
const building = computed(() => catalog.buildings.find((b) => b.name === buildingName.value) ?? catalog.buildings[0])
watch(buildingName, () => (floorName.value = building.value?.floors[0]?.name ?? ''))

/* ───────── 概览 ───────── */
const peak = computed(() => (m.value ? peakSlot(m.value) : null))
const violationTotal = computed(() => m.value?.violations.reduce((s, v) => s + v.count, 0) ?? 0)
const hoursOpen = computed(() => (m.value ? m.value.total.c / HOUR : 0))

const slotLabel = (s: number) => (m.value ? slotLabeler(m.value)(s) : '')
const trend = computed(() => (m.value ? trendOption(m.value) : {}))

const roomRows = computed(() => {
  const b = building.value?.name
  return (m.value?.rooms ?? [])
    .filter((r) => r.building === b)
    .sort((a, c) => rateOf(c) - rateOf(a))
})

const matrixOption = computed(() => {
  const mm = m.value
  const b = building.value
  if (!mm || !b) return {}
  const rooms = b.rooms.map((r) => ({ key: `${b.name}|${r.floorName}|${r.room}`, label: `${r.floorName}·${r.room}`, level: r.level, room: r.room }))
  rooms.sort((a, c) => a.level - c.level || a.room.localeCompare(c.room))
  const agg = new Map(mm.rooms.map((r) => [r.key, r]))
  const data: [number, number, number | null][] = []
  rooms.forEach((r, y) =>
    mm.slots.forEach((s, x) => {
      const a = agg.get(r.key)?.perSlot.get(s)
      data.push([x, y, a && a.c > 0 ? +((a.o / a.c) * 100).toFixed(1) : null])
    })
  )
  return {
    animation: false,
    grid: { left: 64, right: 16, top: 8, bottom: 56 },
    tooltip: {
      ...TOOLTIP,
      formatter: (p: { value: [number, number, number | null] }) =>
        `${esc(rooms[p.value[1]].label)} · ${esc(slotLabel(mm.slots[p.value[0]]))}<br/>使用率 <b>${p.value[2] == null ? '无开放时长' : p.value[2] + '%'}</b>`
    },
    xAxis: { type: 'category', data: mm.slots.map(slotLabel), ...AXIS, splitArea: { show: false } },
    yAxis: { type: 'category', data: rooms.map((r) => r.label), ...AXIS, splitLine: { show: false } },
    visualMap: {
      min: 0,
      max: 100,
      calculable: false,
      orient: 'horizontal',
      left: 'center',
      bottom: 0,
      itemWidth: 12,
      itemHeight: 160,
      textStyle: { color: '#9299a5' },
      inRange: { color: [0, 0.35, 0.65, 1].map(heatColor) },
      formatter: '{value}%'
    },
    series: [{ type: 'heatmap', data, itemStyle: { borderColor: '#171a1f', borderWidth: 1, borderRadius: 2 }, emphasis: { itemStyle: { borderColor: '#fff' } } }]
  }
})

/* ───────── 座位热力 ───────── */
const floorModel = computed(() => building.value?.floors.find((f) => f.name === floorName.value) ?? building.value?.floors[0])
const heatVisuals = computed(() => {
  const out = new Map<number, SeatVisual>()
  for (const s of building.value?.seats ?? []) {
    const a = m.value?.seats.get(s.id)
    out.set(s.id, { state: 'free', heat: a && a.c > 0 ? a.o / a.c : null })
  }
  return out
})
function floorRate(name: string) {
  let o = 0
  let c = 0
  for (const s of building.value?.floors.find((f) => f.name === name)?.seats ?? []) {
    const a = m.value?.seats.get(s.id)
    if (a) {
      o += a.o
      c += a.c
    }
  }
  return c ? pct(o / c) : '—'
}
function heatTip(s: Seat) {
  const a = m.value?.seats.get(s.id)
  return {
    title: `${s.seatCode} · ${s.room} 室 ${Number(s.label)} 号`,
    lines: a && a.c > 0 ? [`使用率 ${pct(a.o / a.c, 1)}`, `实际使用 ${(a.o / HOUR).toFixed(1)} 小时 / 开放 ${(a.c / HOUR).toFixed(1)} 小时`] : ['所选区间内无开放时长', s.status === 'MAINTENANCE' ? '保修中' : '未到时间']
  }
}

/* ───────── 明细（服务端分页） ───────── */
const detail = ref<SeatCell[]>([])
const detailTotal = ref(0)
const detailPage = ref(1)
const detailSize = ref(50)
const detailLoading = ref(false)
const detailError = ref<string | null>(null)
async function loadDetail() {
  const r = range.value
  if (!r || rangeError.value) return
  detailLoading.value = true
  detailError.value = null
  try {
    const p = await statsApi.heatmapPage(r.from, r.to, detailPage.value, detailSize.value)
    detail.value = p.items
    detailTotal.value = p.total
  } catch (e) {
    detailError.value = messageOf(e)
  } finally {
    detailLoading.value = false
  }
}
watch(tab, (t) => t === 'detail' && void loadDetail())
watch([rangeKey, detailSize], () => {
  detailPage.value = 1
  if (tab.value === 'detail') void loadDetail()
})
watch(detailPage, () => void loadDetail())

function exportCsv() {
  const head = ['时段', '座位编号', '楼栋', '楼层', '房间', '实际使用(秒)', '开放时长(秒)', '使用率']
  const rows = detail.value.map((c) => [fmtSlotFull(c.slot, now.value), c.seat.seatCode, c.seat.building, c.seat.floorName, c.seat.room, c.occupiedSeconds, c.capacitySeconds, (c.rate * 100).toFixed(1) + '%'])
  const csv = '\ufeff' + [head, ...rows].map((r) => r.join(',')).join('\n')
  const a = document.createElement('a')
  a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  a.download = `座位使用明细-第${detailPage.value}页.csv`
  a.click()
  URL.revokeObjectURL(a.href)
  message.success('已导出当前页')
}
const goUser = (name: string | null) => router.push({ path: '/admin/users', query: name ? { q: name } : {} })
</script>

<template>
  <div class="page">
    <header class="page-head">
      <div>
        <h1>使用分析</h1>
        <p>使用率 = 学生签到后的实际使用时长 ÷ 座位开放时长（维修中的座位、闭馆时段不计入）。</p>
      </div>
      <div class="actions">
        <n-button secondary :loading="stats.loading" @click="load(true)">刷新</n-button>
      </div>
    </header>

    <div class="toolbar panel">
      <div class="presets">
        <button v-for="p in presets" :key="p.key" class="chip" :class="{ on: preset === p.key }" @click="preset = p.key">{{ p.label }}</button>
        <n-date-picker v-if="preset === 'custom'" v-model:value="custom" type="daterange" size="small" clearable :is-date-disabled="(t: number) => t > Date.now()" style="width: 260px" />
      </div>
      <span class="muted range num">{{ rangeLabel }}</span>
    </div>
    <p v-if="rangeError" class="warn-line">{{ rangeError }}</p>
    <p v-else-if="heavy" class="warn-line">所选范围的数据量较大（接口会返回全部座位×时段明细），加载可能需要几十秒。</p>

    <StateBlock :loading="stats.loading && !m" :error="stats.error" :min-height="320" @retry="load(true)">
      <template v-if="m">
        <div class="grid cols-4 tiles">
          <StatTile label="平均使用率" :value="m.total.c ? pct(rateOf(m.total), 1) : '—'" tone="gold" :hint="`有效座位时长 ${hoursOpen.toFixed(0)} 小时`" />
          <StatTile label="高峰时段" :value="peak ? pct(peak.rate) : '—'" :hint="peak ? fmtSlotFull(peak.slot, now) : '区间内没有开放时段'" />
          <StatTile label="违约人次" :value="violationTotal" unit="次" :tone="violationTotal ? 'orange' : 'default'" hint="区间内超时未签到" />
          <StatTile label="违约用户" :value="m.violations.length" unit="人" />
        </div>

        <div class="tabs">
          <button class="chip" :class="{ on: tab === 'overview' }" @click="tab = 'overview'">趋势与排名</button>
          <button class="chip" :class="{ on: tab === 'floor' }" @click="tab = 'floor'">座位热力图</button>
          <button class="chip" :class="{ on: tab === 'detail' }" @click="tab = 'detail'">数据明细</button>
          <span class="sp" />
          <div v-if="tab !== 'detail' && catalog.buildings.length > 1" class="seg">
            <button v-for="b in catalog.buildings" :key="b.name" :class="{ on: b.name === buildingName }" @click="buildingName = b.name">{{ b.name }}</button>
          </div>
        </div>

        <template v-if="tab === 'overview'">
          <section class="panel">
            <div class="panel-head"><h2>使用率趋势</h2><small>按小时，全部 / 分楼栋</small></div>
            <div class="pad"><ChartBase :option="trend" :height="280" /></div>
          </section>

          <div class="grid split-2-1 gap">
            <section class="panel">
              <div class="panel-head"><h2>{{ building?.name }} · 自习室 × 时段</h2><small>颜色越暖越拥挤</small></div>
              <div class="pad"><ChartBase :option="matrixOption" :height="Math.max(260, (building?.rooms.length ?? 8) * 22 + 90)" /></div>
            </section>
            <div class="stack">
              <section class="panel">
                <div class="panel-head"><h2>自习室使用率排行</h2></div>
                <div class="rank">
                  <div v-for="(r, i) in roomRows.slice(0, 8)" :key="r.key" class="rrow">
                    <span class="n num">{{ i + 1 }}</span>
                    <span class="nm">{{ r.floorName }} · {{ r.room }}</span>
                    <span class="bar"><i :style="{ width: Math.min(100, rateOf(r) * 100) + '%', background: heatColor(rateOf(r)) }" /></span>
                    <span class="num v">{{ r.c ? pct(rateOf(r)) : '—' }}</span>
                  </div>
                </div>
              </section>
              <section class="panel">
                <div class="panel-head"><h2>违约排行</h2><small>超时未签到次数</small></div>
                <div v-if="m.violations.length" class="viol">
                  <div v-for="v in m.violations.slice(0, 6)" :key="v.userId" class="vrow">
                    <span class="ellipsis">{{ v.username ?? `用户 #${v.userId}` }}</span>
                    <b class="num">{{ v.count }}</b>
                    <n-button quaternary size="tiny" @click="goUser(v.username)">处理</n-button>
                  </div>
                </div>
                <div v-else class="none">区间内没有违约记录</div>
              </section>
            </div>
          </div>
        </template>

        <section v-else-if="tab === 'floor'" class="panel stage-card">
          <SeatStage
            v-if="building && floorModel"
            v-model:floor="floorName"
            v-model:mode="mode"
            :building="building"
            :visuals="heatVisuals"
            heat-mode
            :title="`${building.name} · ${floorModel.name}`"
            :subtitle="`区间内平均使用率 ${floorRate(floorModel.name)} · 灰色表示无开放时长`"
            :tip-for="heatTip"
            badge-color="#d9b879"
            :floor-badge="floorRate"
            @seat-click="() => {}"
          />
        </section>

        <section v-else class="panel">
          <div class="panel-head">
            <h2>座位 × 时段明细</h2>
            <n-button size="small" secondary :disabled="!detail.length" @click="exportCsv">导出本页 CSV</n-button>
          </div>
          <StateBlock :loading="detailLoading && !detail.length" :error="detailError" :min-height="200" @retry="loadDetail">
            <table class="tbl">
              <thead>
                <tr><th>时段</th><th>座位</th><th>位置</th><th>实际使用</th><th>开放时长</th><th>使用率</th></tr>
              </thead>
              <tbody>
                <tr v-for="c in detail" :key="`${c.slot}-${c.seat.id}`">
                  <td class="num">{{ fmtSlotFull(c.slot, now) }}</td>
                  <td class="num gold">{{ c.seat.seatCode }}</td>
                  <td>{{ c.seat.building }} {{ c.seat.floorName }} · {{ c.seat.room }}</td>
                  <td class="num">{{ Math.round(c.occupiedSeconds / 60) }} 分钟</td>
                  <td class="num">{{ Math.round(c.capacitySeconds / 60) }} 分钟</td>
                  <td><span class="mini"><i :style="{ width: c.rate * 100 + '%', background: heatColor(c.rate) }" /></span><span class="num">{{ c.capacitySeconds ? pct(c.rate) : '—' }}</span></td>
                </tr>
              </tbody>
            </table>
            <div class="pager">
              <n-pagination v-model:page="detailPage" v-model:page-size="detailSize" :item-count="detailTotal" :page-sizes="[20, 50, 100, 200]" show-size-picker />
            </div>
          </StateBlock>
        </section>
      </template>
    </StateBlock>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  margin-bottom: 12px;
}
.presets {
  display: flex;
  gap: 8px;
  align-items: center;
}
.range {
  font-size: 12px;
}
.warn-line {
  margin: 0 0 12px;
  font-size: 12.5px;
  color: var(--repair);
}
.tiles {
  margin: 4px 0 18px;
}
.tabs {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 14px;
}
.sp {
  flex: 1;
}
.seg {
  display: flex;
  padding: 3px;
  background: #11151a;
  border: 1px solid #2f353e;
  border-radius: 10px;
}
.seg button {
  padding: 6px 16px;
  border-radius: 7px;
  color: #9ba2ad;
  font-size: 12.5px;
}
.seg button.on {
  background: #333a43;
  color: #fff;
}
.pad {
  padding: 10px 14px 6px;
}
.gap {
  margin-top: 16px;
}
.stack {
  display: grid;
  gap: 16px;
  align-content: start;
}
.rank,
.viol {
  padding: 8px 20px 14px;
}
.rrow {
  display: grid;
  grid-template-columns: 22px 1fr 90px 44px;
  gap: 10px;
  align-items: center;
  padding: 8px 0;
  font-size: 13px;
}
.rrow .n {
  color: var(--faint);
  font-size: 12px;
}
.bar,
.mini {
  display: inline-block;
  height: 6px;
  background: #262b33;
  border-radius: 4px;
  overflow: hidden;
}
.bar {
  width: 100%;
}
.mini {
  width: 60px;
  margin-right: 8px;
  vertical-align: middle;
}
.bar i,
.mini i {
  display: block;
  height: 100%;
}
.v {
  text-align: right;
}
.vrow {
  display: grid;
  grid-template-columns: 1fr 40px auto;
  gap: 8px;
  align-items: center;
  padding: 7px 0;
  font-size: 13px;
  border-bottom: 1px solid var(--line);
}
.vrow:last-child {
  border-bottom: 0;
}
.vrow b {
  color: var(--repair);
  text-align: right;
}
.none {
  padding: 28px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
.stage-card {
  height: 680px;
  overflow: hidden;
}
.tbl {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.tbl th {
  text-align: left;
  padding: 10px 22px;
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
  background: #1a1e24;
  border-bottom: 1px solid var(--line);
}
.tbl td {
  padding: 10px 22px;
  border-bottom: 1px solid var(--line);
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 22px;
}
</style>
