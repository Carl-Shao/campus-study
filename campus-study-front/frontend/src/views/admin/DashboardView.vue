<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { reservationApi } from '@/api'
import { messageOf } from '@/api/errors'
import { useCatalogStore } from '@/stores/catalog'
import { useStatsStore } from '@/stores/stats'
import { useUsersAdminStore } from '@/stores/usersAdmin'
import { useNow } from '@/composables/useNow'
import { usePolling } from '@/composables/usePolling'
import ChartBase from '@/components/charts/ChartBase.vue'
import { trendOption } from '@/components/charts/options'
import StatTile from '@/components/common/StatTile.vue'
import { heatColor } from '@/utils/seatState'
import { seatBlock, isOpenAt } from '@/utils/slots'
import { pct, rateOf } from '@/utils/stats'
import { HOUR, ceilToHour, dayStart, floorToHour, fmtHMS } from '@/utils/time'

const catalog = useCatalogStore()
const stats = useStatsStore()
const users = useUsersAdminStore()
const router = useRouter()
const now = useNow()

const errors = ref<string[]>([])
const occNow = ref<number | null>(null)
const updatedAt = ref(0)

async function load(force = false) {
  errors.value = []
  const from = dayStart(now.value)
  const to = Math.max(from + HOUR, ceilToHour(now.value))
  const slot = floorToHour(now.value)
  const jobs: [string, Promise<unknown>][] = [
    ['座位', catalog.load(force)],
    ['统计', stats.load(from, to, force)],
    ['用户', users.loadAll(force)],
    ['当前占用', reservationApi.occupancy(slot).then((ids) => (occNow.value = ids.length))]
  ]
  const res = await Promise.allSettled(jobs.map((j) => j[1]))
  res.forEach((r, i) => r.status === 'rejected' && errors.value.push(`${jobs[i][0]}：${messageOf(r.reason)}`))
  updatedAt.value = now.value
}
onMounted(() => void load())
usePolling(() => load(true), 120_000)

const seats = computed(() => catalog.seats)
const bookable = computed(() => seats.value.filter((s) => !seatBlock(s) && isOpenAt(s, floorToHour(now.value))))
const maint = computed(() => catalog.maintenance)
const blockedUsers = computed(() => users.all?.filter((u) => u.blocked).length ?? 0)
const m = computed(() => stats.model)
const trend = computed(() => (m.value ? trendOption(m.value) : {}))

const floorRows = computed(() => {
  if (!m.value) return []
  const map = new Map<string, { building: string; floor: string; o: number; c: number }>()
  for (const r of m.value.rooms) {
    const k = `${r.building}|${r.floorName}`
    const a = map.get(k) ?? { building: r.building, floor: r.floorName, o: 0, c: 0 }
    a.o += r.o
    a.c += r.c
    map.set(k, a)
  }
  return [...map.values()]
})
const buildingsOfFloors = computed(() => [...new Set(floorRows.value.map((f) => f.building))])
</script>

<template>
  <div class="page">
    <header class="page-head">
      <div>
        <h1>运营总览</h1>
        <p>今天的座位使用情况、异常账号和需要处理的维修座位。<span v-if="updatedAt" class="faint num"> 更新于 {{ fmtHMS(updatedAt) }}</span></p>
      </div>
      <div class="actions"><n-button secondary :loading="stats.loading" @click="load(true)">刷新</n-button></div>
    </header>

    <div v-if="errors.length" class="alert">部分数据加载失败：{{ errors.join('；') }}</div>

    <div class="grid cols-6 tiles">
      <StatTile label="座位总数" :value="seats.length" :hint="`${catalog.buildings.length} 栋楼 · ${catalog.rooms.length} 间自习室`" />
      <StatTile label="当前可预约座位" :value="bookable.length" tone="green" hint="不含维修与未开放" />
      <StatTile label="当前时段已预约" :value="occNow ?? '—'" tone="gold" :hint="occNow != null && bookable.length ? `占可约座位 ${pct(occNow / bookable.length)}` : ''" />
      <StatTile label="维修中" :value="maint.length" :tone="maint.length ? 'orange' : 'default'" hint="个座位" />
      <StatTile label="注册用户" :value="users.total" hint="含管理员" />
      <StatTile label="黑名单用户" :value="blockedUsers" :tone="blockedUsers ? 'red' : 'default'" />
    </div>

    <div class="grid split-2-1">
      <section class="panel">
        <div class="panel-head">
          <h2>今日使用率</h2>
          <small v-if="m">平均 <b class="num gold">{{ m.total.c ? pct(rateOf(m.total), 1) : '—' }}</b></small>
        </div>
        <div class="pad">
          <div v-if="stats.loading && !m" class="ph">加载中…</div>
          <div v-else-if="stats.error && !m" class="ph err">{{ stats.error }}</div>
          <ChartBase v-else :option="trend" :height="270" />
        </div>
      </section>

      <section class="panel">
        <div class="panel-head"><h2>楼层使用率</h2><small>今天累计</small></div>
        <div class="floors">
          <template v-for="b in buildingsOfFloors" :key="b">
            <div class="bname">{{ b }}</div>
            <div v-for="f in floorRows.filter((x) => x.building === b)" :key="f.floor" class="frow">
              <span>{{ f.floor }}</span>
              <span class="bar"><i :style="{ width: Math.min(100, rateOf(f) * 100) + '%', background: heatColor(rateOf(f)) }" /></span>
              <span class="num v">{{ f.c ? pct(rateOf(f)) : '—' }}</span>
            </div>
          </template>
          <div v-if="!floorRows.length" class="none">暂无数据</div>
        </div>
      </section>
    </div>

    <div class="grid cols-2 gap">
      <section class="panel">
        <div class="panel-head">
          <h2>待处理 · 维修中的座位</h2>
          <n-button quaternary size="small" @click="router.push('/admin/seats')">去座位管理</n-button>
        </div>
        <div v-if="maint.length" class="rows">
          <div v-for="s in maint.slice(0, 7)" :key="s.id" class="row">
            <span class="num gold">{{ s.seatCode }}</span>
            <span class="muted">{{ s.building }} {{ s.floorName }} · {{ s.room }}</span>
            <span class="reason ellipsis">{{ s.statusReason || '未填写原因' }}</span>
          </div>
          <div v-if="maint.length > 7" class="more">另有 {{ maint.length - 7 }} 个座位在维修</div>
        </div>
        <div v-else class="none">没有维修中的座位</div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <h2>今日违约用户</h2>
          <n-button quaternary size="small" @click="router.push('/admin/users')">去用户管理</n-button>
        </div>
        <div v-if="m?.violations.length" class="rows">
          <div v-for="v in m.violations.slice(0, 7)" :key="v.userId" class="row two">
            <span>{{ v.username ?? `用户 #${v.userId}` }}</span>
            <b class="num">{{ v.count }} 次</b>
          </div>
        </div>
        <div v-else class="none">今天还没有违约记录</div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.tiles {
  margin-bottom: 16px;
}
.alert {
  margin-bottom: 14px;
  padding: 10px 14px;
  border: 1px solid var(--orange-line);
  background: var(--orange-bg);
  color: #e3c9a6;
  border-radius: var(--radius);
  font-size: 12.5px;
}
.pad {
  padding: 10px 14px 6px;
}
.ph {
  height: 270px;
  display: grid;
  place-items: center;
  color: var(--muted);
}
.ph.err {
  color: #e39aa2;
}
.gap {
  margin-top: 16px;
}
.floors {
  padding: 10px 22px 16px;
}
.bname {
  margin: 10px 0 2px;
  font-size: 12px;
  font-weight: 700;
  color: #858d99;
}
.frow {
  display: grid;
  grid-template-columns: 34px 1fr 44px;
  gap: 10px;
  align-items: center;
  padding: 6px 0;
  font-size: 13px;
}
.bar {
  height: 6px;
  background: #262b33;
  border-radius: 4px;
  overflow: hidden;
}
.bar i {
  display: block;
  height: 100%;
}
.v {
  text-align: right;
}
.rows {
  padding: 6px 22px 12px;
}
.row {
  display: grid;
  grid-template-columns: 1fr 1.3fr 1.4fr;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}
.row.two {
  grid-template-columns: 1fr auto;
}
.row:last-child {
  border-bottom: 0;
}
.row b {
  color: var(--repair);
}
.reason {
  color: var(--text-2);
}
.more {
  padding-top: 10px;
  font-size: 12px;
  color: var(--muted);
}
.none {
  padding: 32px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
</style>
