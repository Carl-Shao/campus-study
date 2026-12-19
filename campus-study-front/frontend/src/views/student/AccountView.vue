<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useBookingStore } from '@/stores/bookings'
import { useCatalogStore } from '@/stores/catalog'
import { useNow } from '@/composables/useNow'
import { BLACKLIST_BELOW, INITIAL_CREDIT, PENALTY_STEPS, nextPenalty, violationsUntilBlocked } from '@/utils/credit'
import { fmtSlotFull } from '@/utils/time'
import CreditRing from '@/components/common/CreditRing.vue'
import StatTile from '@/components/common/StatTile.vue'

const router = useRouter()
const auth = useAuthStore()
const bookings = useBookingStore()
const catalog = useCatalogStore()
const now = useNow()
const acc = computed(() => auth.account)

onMounted(() => {
  void auth.fetchMe().catch(() => {})
  void bookings.refresh().catch(() => {})
})

const expired = computed(() => bookings.items.filter((b) => b.state === 'EXPIRED'))
const stat = computed(() => ({
  done: bookings.items.filter((b) => b.state === 'COMPLETED').length,
  cancelled: bookings.items.filter((b) => b.state === 'CANCELLED').length,
  expired: expired.value.length
}))
const left = computed(() => (acc.value ? violationsUntilBlocked(acc.value.credit, acc.value.consecutiveNoShows) : 0))
const seatCode = (id: number) => catalog.byId.get(id)?.seatCode ?? `座位 #${id}`
</script>

<template>
  <div v-if="acc" class="page">
    <header class="page-head">
      <div>
        <h1>信用与账号</h1>
        <p>准时签到会保持良好的信用记录；连续违约会加重扣分，信用过低将无法预约。</p>
      </div>
      <div class="actions"><n-button type="primary" @click="router.push({ name: 'booking' })">立即预约</n-button><n-button secondary class="logout-btn" @click="auth.logout()">退出登录</n-button></div>
    </header>

    <div class="grid cols-2 top">
      <section class="panel panel-pad me">
        <CreditRing :credit="acc.credit" :blocked="acc.blocked" />
        <div class="info">
          <div class="name">{{ acc.username }}</div>
          <div class="tags">
            <span v-if="acc.blocked" class="tag red"><i />已被拉黑</span>
            <span v-else class="tag green"><i />状态正常</span>
            <span class="tag gray">学生账号 · ID {{ acc.id }}</span>
          </div>
          <p v-if="acc.blocked">当前信用 {{ acc.credit }} 分（拉黑线 {{ BLACKLIST_BELOW }} 分）。拉黑期间无法新建预约，已有预约不受影响。请联系管理员处理。</p>
          <p v-else-if="acc.consecutiveNoShows === 0">信用良好。下次违约将扣 <b class="num">{{ nextPenalty(0) }}</b> 分。</p>
          <p v-else>
            已连续违约 <b class="num">{{ acc.consecutiveNoShows }}</b> 次，再违约一次将扣 <b class="num">{{ nextPenalty(acc.consecutiveNoShows) }}</b> 分。按此速度再违约
            <b class="num">{{ left }}</b> 次就会被拉黑，成功签到一次即可清零连续违约。
          </p>
        </div>
      </section>

      <section class="grid cols-2 tiles">
        <StatTile label="连续违约" :value="acc.consecutiveNoShows" unit="次" :tone="acc.consecutiveNoShows ? 'orange' : 'green'" />
        <StatTile label="下次违约扣分" :value="nextPenalty(acc.consecutiveNoShows)" unit="分" />
        <StatTile label="已完成" :value="stat.done" unit="次" tone="green" hint="已加载的记录内统计" />
        <StatTile label="超时释放" :value="stat.expired" unit="次" :tone="stat.expired ? 'red' : 'default'" :hint="`已取消 ${stat.cancelled} 次，不计违约`" />
      </section>
    </div>

    <div class="grid cols-2">
      <section class="panel">
        <div class="panel-head"><h2>信用规则</h2></div>
        <ul class="rules">
          <li>新账号信用分为 <b class="num">{{ INITIAL_CREDIT }}</b>。</li>
          <li>预约后未在签到截止前签到，座位自动释放，按<b>连续违约次数</b>扣分：第 1 次 {{ PENALTY_STEPS[0] }} 分，第 2 次 {{ PENALTY_STEPS[1] }} 分，第 3 次及以后每次 {{ PENALTY_STEPS[2] }} 分。</li>
          <li>成功签到一次，连续违约次数清零。</li>
          <li>信用分低于 <b class="num">{{ BLACKLIST_BELOW }}</b> 会被列入黑名单，无法新建预约；管理员解除后可继续预约（解除拉黑不会恢复分数）。</li>
          <li>主动取消预约不扣分，但请在签到截止前取消，截止后座位会按超时处理。</li>
        </ul>
      </section>

      <section class="panel">
        <div class="panel-head"><h2>最近的违约记录</h2><small>来自已加载的预约记录</small></div>
        <div v-if="expired.length" class="viol">
          <div v-for="b in expired.slice(0, 8)" :key="b.id" class="vrow">
            <span class="num gold">{{ seatCode(b.seatId) }}</span>
            <span class="num">{{ fmtSlotFull(b.slot, now) }}</span>
            <span class="tag red">超时未签到</span>
          </div>
        </div>
        <div v-else class="none">没有违约记录，继续保持 👍</div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.logout-btn {
  color: #c25666 !important;
  border-color: #93354a !important;
  --n-text-color: #c25666 !important;
  --n-text-color-hover: #d4707f !important;
  --n-text-color-pressed: #c25666 !important;
  --n-text-color-focus: #d4707f !important;
  --n-border-color: #93354a !important;
  --n-border-color-hover: #b04a5e !important;
  --n-border-color-pressed: #93354a !important;
  --n-border-color-focus: #b04a5e !important;
  --n-color-hover: rgba(147, 53, 74, 0.14) !important;
  --n-color-focus: rgba(147, 53, 74, 0.14) !important;
  --n-color-pressed: rgba(147, 53, 74, 0.2) !important;
  --n-ripple-color: rgba(147, 53, 74, 0.3) !important;
}
.top {
  grid-template-columns: 1.25fr 1fr;
  margin-bottom: 16px;
}
.me {
  display: flex;
  gap: 28px;
  align-items: center;
}
.info {
  flex: 1;
  min-width: 0;
}
.name {
  font: 700 22px var(--font-display);
  letter-spacing: -0.02em;
}
.tags {
  display: flex;
  gap: 6px;
  margin: 10px 0 12px;
  flex-wrap: wrap;
}
.info p {
  margin: 0;
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.75;
}
.tiles {
  align-content: stretch;
}
.rules {
  margin: 0;
  padding: 18px 22px 20px 40px;
  display: grid;
  gap: 10px;
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.7;
}
.viol {
  padding: 6px 22px 14px;
}
.vrow {
  display: grid;
  grid-template-columns: 1fr 1.5fr auto;
  gap: 12px;
  align-items: center;
  padding: 11px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}
.vrow:last-child {
  border-bottom: 0;
}
.none {
  padding: 32px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
</style>
