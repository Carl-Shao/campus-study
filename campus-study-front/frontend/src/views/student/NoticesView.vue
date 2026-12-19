<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { Notice } from '@/api/types'
import { bookingIdOf, useNoticeStore } from '@/stores/notices'
import { useBookingStore } from '@/stores/bookings'
import { useCatalogStore } from '@/stores/catalog'
import { useNow } from '@/composables/useNow'
import { fmtSlotFull } from '@/utils/time'
import StateBlock from '@/components/common/StateBlock.vue'

const notices = useNoticeStore()
const bookings = useBookingStore()
const catalog = useCatalogStore()
const router = useRouter()
const now = useNow()
const error = ref<string | null>(null)

const KIND: Record<string, { label: string; tone: string; text: string }> = {
  RESERVED: { label: '预约成功', tone: 'green', text: '请在时段开始后按时签到。' },
  EXPIRED: { label: '超时释放', tone: 'orange', text: '未在截止前签到，座位已释放，并已扣除信用分。' },
  BLACKLIST: { label: '账号受限', tone: 'red', text: '信用分过低或被管理员处理，暂时无法预约。' }
}
const meta = (n: Notice) => KIND[n.kind] ?? { label: '系统通知', tone: 'gray', text: n.message }

const filter = ref('all')
const kinds = computed(() => [...new Set(notices.items.map((n) => n.kind))])
const list = computed(() => notices.items.filter((n) => filter.value === 'all' || n.kind === filter.value))

function booking(n: Notice) {
  const id = bookingIdOf(n)
  return id == null ? null : bookings.items.find((b) => b.id === id) ?? null
}
function where(n: Notice) {
  const b = booking(n)
  if (!b) return ''
  const s = catalog.byId.get(b.seatId)
  return `${s ? `${s.seatCode} · ${s.building} ${s.floorName} ${s.room} 室` : `座位 #${b.seatId}`} · ${fmtSlotFull(b.slot, now.value)}`
}

onMounted(async () => {
  try {
    await Promise.all([notices.load(), bookings.loaded ? Promise.resolve() : bookings.refresh()])
  } catch {
    error.value = '消息加载失败'
  }
})
// 离开页面时再标记已读，进入期间仍能看到“新”标记
onBeforeUnmount(() => notices.markAllRead())
</script>

<template>
  <div class="page">
    <header class="page-head">
      <div>
        <h1>消息中心</h1>
        <p>预约结果、超时释放和账号状态变化会出现在这里。</p>
      </div>
      <div class="actions">
        <n-button secondary :disabled="!notices.unread" @click="notices.markAllRead()">全部标为已读</n-button>
      </div>
    </header>

    <StateBlock :loading="!notices.loaded && notices.loading" :error="error" :empty="notices.loaded && !notices.items.length" empty-title="还没有消息" empty-text="完成预约或发生超时释放后，会在这里收到通知。" @retry="notices.load()">
      <div class="filters">
        <button class="chip" :class="{ on: filter === 'all' }" @click="filter = 'all'">全部 <span class="num">{{ notices.items.length }}</span></button>
        <button v-for="k in kinds" :key="k" class="chip" :class="{ on: filter === k }" @click="filter = k">{{ KIND[k]?.label ?? k }}</button>
      </div>
      <div class="list panel">
        <article v-for="n in list" :key="n.eventKey" class="item" :class="{ unread: notices.isUnread(n) }">
          <i class="dot" :class="meta(n).tone" />
          <div class="body">
            <div class="row1">
              <b>{{ meta(n).label }}</b>
              <span v-if="notices.isUnread(n)" class="tag gold">新</span>
            </div>
            <p>{{ meta(n).text }}</p>
            <small v-if="where(n)" class="num">{{ where(n) }}</small>
          </div>
          <n-button v-if="booking(n)" quaternary size="small" @click="router.push('/reservations')">查看预约</n-button>
        </article>
      </div>
    </StateBlock>
  </div>
</template>

<style scoped>
.page {
  max-width: 860px;
}
.filters {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 22px;
  border-bottom: 1px solid var(--line);
}
.item:last-child {
  border-bottom: 0;
}
.item.unread {
  background: #1b1d1b;
}
.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #8e96a2;
}
.dot.green {
  background: var(--free);
}
.dot.orange {
  background: var(--repair);
}
.dot.red {
  background: var(--occupied);
}
.body {
  flex: 1;
  min-width: 0;
}
.row1 {
  display: flex;
  align-items: center;
  gap: 8px;
}
.body p {
  margin: 2px 0 0;
  font-size: 13px;
  color: var(--text-2);
}
.body small {
  display: block;
  margin-top: 4px;
  color: var(--faint);
  font-size: 12px;
}
</style>
