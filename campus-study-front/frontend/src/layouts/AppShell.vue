<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  GridOutline,
  TimeOutline,
  NotificationsOutline,
  StatsChartOutline,
  ConstructOutline,
  PeopleOutline,
  SpeedometerOutline,
  ChevronDownOutline,
  HomeOutline
} from '@vicons/ionicons5'
import { useAuthStore } from '@/stores/auth'
import { useBookingStore } from '@/stores/bookings'
import { useNoticeStore } from '@/stores/notices'
import { useCatalogStore } from '@/stores/catalog'
import { usePolling } from '@/composables/usePolling'
import { useNow } from '@/composables/useNow'
import { dayLabel, fmtHM, fmtMD, weekdayOf } from '@/utils/time'
import { CREDIT_COLOR, creditLevel } from '@/utils/credit'
import BrandLogo from '@/components/common/BrandLogo.vue'
import { animateEntrance } from '@/composables/useEntrance'

const auth = useAuthStore()
const bookings = useBookingStore()
const notices = useNoticeStore()
const catalog = useCatalogStore()
const route = useRoute()
const now = useNow()
const pageRef = ref<HTMLElement | null>(null)

// 路由切换时给新页面做入场动画（懒加载组件需等一帧渲染）
watch(
  () => route.fullPath,
  async () => {
    await nextTick()
    await new Promise((r) => requestAnimationFrame(() => r(null)))
    animateEntrance(pageRef.value)
  },
  { immediate: true }
)

const studentNav = [
  { to: '/', label: '首页', icon: HomeOutline },
  { to: '/booking', label: '选座预约', icon: GridOutline },
  { to: '/reservations', label: '我的预约', icon: TimeOutline },
  { to: '/notices', label: '消息', icon: NotificationsOutline }
]
const adminNav = [
  { to: '/admin', label: '运营总览', icon: SpeedometerOutline },
  { to: '/admin/analytics', label: '使用分析', icon: StatsChartOutline },
  { to: '/admin/seats', label: '座位管理', icon: ConstructOutline },
  { to: '/admin/users', label: '用户管理', icon: PeopleOutline }
]
const nav = computed(() => (auth.isAdmin ? adminNav : studentNav))
const isActive = (to: string) => (to === '/admin' || to === '/' ? route.path === to : route.path.startsWith(to))

const acc = computed(() => auth.account)
const level = computed(() => (acc.value ? creditLevel(acc.value.credit, acc.value.blocked) : 'good'))
const clock = computed(() => `${dayLabel(now.value, now.value)} ${fmtMD(now.value)} ${weekdayOf(now.value)} ${fmtHM(now.value)}`)

async function loadStudentData() {
  await Promise.allSettled([bookings.refresh(), notices.load()])
}

onMounted(() => {
  void catalog.load().catch(() => {})
  if (!auth.isAdmin) void loadStudentData()
})
watch(
  () => auth.isAdmin,
  (admin) => {
    if (!admin) void loadStudentData()
  }
)
usePolling(() => {
  if (auth.isAdmin) return
  return Promise.allSettled([bookings.refresh(), notices.load()])
}, 30_000)

const menu = [{ label: '退出登录', key: 'logout' }]
const onMenu = (k: string) => k === 'logout' && void auth.logout()
</script>

<template>
  <div class="app">
    <header class="topbar">
      <router-link to="/" class="brand">
        <BrandLogo :size="32" />
        <span>
          <strong>校园自习座位预约</strong>
          <small>{{ auth.isAdmin ? '管理后台' : '图书馆 · 教学楼' }}</small>
        </span>
      </router-link>

      <nav class="nav">
        <router-link v-for="n in nav" :key="n.to" :to="n.to" class="nav-item" :class="{ on: isActive(n.to) }">
          <n-icon :component="n.icon" :size="16" />
          {{ n.label }}
          <i v-if="n.to === '/notices' && notices.unread" class="badge num">{{ notices.unread > 9 ? '9+' : notices.unread }}</i>
        </router-link>
      </nav>

      <div class="right">
        <span class="clock num">{{ clock }}</span>
        <span v-if="acc && !auth.isAdmin" class="credit" :style="{ color: CREDIT_COLOR[level], borderColor: CREDIT_COLOR[level] + '66' }">
          信用 <b class="num">{{ acc.credit }}</b>
        </span>
        <n-dropdown trigger="click" :options="menu" placement="bottom-end" @select="onMenu">
          <button class="user">
            <span class="avatar">{{ (acc?.username ?? '?').slice(0, 1).toUpperCase() }}</span>
            <span class="uname ellipsis">{{ acc?.username }}</span>
            <span v-if="auth.isAdmin" class="tag gold">管理员</span>
            <n-icon :component="ChevronDownOutline" :size="14" />
          </button>
        </n-dropdown>
      </div>
    </header>

    <div v-if="acc?.blocked && !auth.isAdmin" class="banner">
      账号已被列入黑名单，暂时无法预约座位（当前信用分 {{ acc.credit }}）。已有预约不受影响，如有疑问请联系管理员。
    </div>

    <main class="content">
      <div :key="route.fullPath" ref="pageRef" class="page-anim">
        <router-view />
      </div>
    </main>
  </div>
</template>

<style scoped>
.app {
  height: 100vh;
  min-height: 680px;
  display: grid;
  grid-template-rows: var(--topbar-h) auto 1fr;
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 0 28px;
  border-bottom: 1px solid var(--line);
  background: var(--panel);
  z-index: 5;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  color: var(--text);
  flex-shrink: 0;
}
.brand strong {
  display: block;
  font: 700 14px var(--font-display);
  letter-spacing: 0.04em;
}
.brand small {
  display: block;
  color: var(--muted);
  font-size: 11px;
  margin-top: 1px;
}
.nav {
  display: flex;
  gap: 4px;
  padding: 4px;
  background: var(--panel-2);
  border: 1px solid var(--line);
  border-radius: 11px;
}
.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 15px;
  border-radius: 7px;
  color: var(--muted);
  font-size: 13px;
  transition: 0.15s;
}
.nav-item:hover {
  color: var(--text);
}
.nav-item.on {
  background: var(--panel-3);
  color: var(--gold-deep);
  box-shadow: 0 2px 8px rgba(60, 50, 20, 0.12);
}
.nav-item.on :deep(.n-icon) {
  color: var(--gold);
}
.badge {
  font-style: normal;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 9px;
  background: var(--occupied);
  color: #fff;
  font-size: 10.5px;
  font-weight: 700;
  display: grid;
  place-items: center;
}
.right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}
.clock {
  font-size: 12px;
  color: var(--muted);
}
.credit {
  font-size: 12px;
  padding: 4px 10px;
  border: 1px solid;
  border-radius: 20px;
}
.user {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border-radius: 22px;
  border: 1px solid transparent;
  color: var(--text-2);
  font-size: 13px;
}
.user:hover {
  border-color: var(--line-2);
}
.avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: #343943;
  display: grid;
  place-items: center;
  font: 700 12px var(--font-display);
  color: var(--gold-soft);
}
.uname {
  max-width: 110px;
}
.banner {
  padding: 10px 28px;
  background: var(--red-bg);
  border-bottom: 1px solid var(--red-line);
  color: #9c3a48;
  font-size: 13px;
}
.content {
  min-height: 0;
  overflow: auto;
  position: relative;
}
.page-anim {
  display: contents;
}
</style>
