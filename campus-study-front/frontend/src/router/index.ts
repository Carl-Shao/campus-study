import { createRouter, createWebHistory } from 'vue-router'
import type { Role } from '@/api/types'
import { useAuthStore } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    guest?: boolean
    requiresAuth?: boolean
    roles?: Role[]
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/auth/LoginView.vue'), meta: { guest: true, title: '登录' } },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/auth/LoginView.vue'),
      props: { mode: 'register' },
      meta: { guest: true, title: '注册' }
    },
    {
      path: '/',
      component: () => import('@/layouts/AppShell.vue'),
      meta: { requiresAuth: true },
      children: [
        // 学生端：首页直接复用信用与账号页
        { path: '', name: 'home', component: () => import('@/views/student/AccountView.vue'), meta: { roles: ['STUDENT'], title: '首页' } },
        { path: 'booking', name: 'booking', component: () => import('@/views/student/BookingView.vue'), meta: { roles: ['STUDENT'], title: '选座预约' } },
        { path: 'reservations', name: 'reservations', component: () => import('@/views/student/ReservationsView.vue'), meta: { roles: ['STUDENT'], title: '我的预约' } },
        { path: 'notices', name: 'notices', component: () => import('@/views/student/NoticesView.vue'), meta: { roles: ['STUDENT'], title: '消息中心' } },
        // 管理端
        { path: 'admin', name: 'admin-dashboard', component: () => import('@/views/admin/DashboardView.vue'), meta: { roles: ['ADMIN'], title: '运营总览' } },
        { path: 'admin/analytics', name: 'admin-analytics', component: () => import('@/views/admin/AnalyticsView.vue'), meta: { roles: ['ADMIN'], title: '使用分析' } },
        { path: 'admin/seats', name: 'admin-seats', component: () => import('@/views/admin/SeatsAdminView.vue'), meta: { roles: ['ADMIN'], title: '座位管理' } },
        { path: 'admin/users', name: 'admin-users', component: () => import('@/views/admin/UsersAdminView.vue'), meta: { roles: ['ADMIN'], title: '用户管理' } },
        { path: '403', name: 'forbidden', component: () => import('@/views/error/ErrorView.vue'), props: { code: 403 }, meta: { title: '无权访问' } },
        { path: ':pathMatch(.*)*', name: 'not-found', component: () => import('@/views/error/ErrorView.vue'), props: { code: 404 }, meta: { title: '页面不存在' } }
      ]
    }
  ]
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  // 管理员没有学生首页，访问 / 直接去运营总览
  if (to.name === 'home' && auth.isAuthed && auth.isAdmin) return { name: 'admin-dashboard' }

  if (to.meta.guest) return auth.isAuthed ? auth.homePath : true

  if (to.matched.some((r) => r.meta.requiresAuth)) {
    if (!auth.isAuthed) {
      return { name: 'login', query: to.fullPath === '/' ? {} : { redirect: to.fullPath } }
    }
    if (!auth.account) {
      try {
        await auth.fetchMe()
      } catch {
        if (!auth.isAuthed) return { name: 'login' }
      }
    }
    const roles = to.meta.roles
    if (roles && auth.role && !roles.includes(auth.role)) return { name: 'forbidden' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 校园自习座位预约` : '校园自习座位预约'
})

export default router
