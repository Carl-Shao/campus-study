import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import './styles/base.css'

async function start() {
  const app = createApp(App)
  app.use(createPinia())
  // 先恢复会话再挂载路由，避免已登录用户刷新时闪一下登录页
  await useAuthStore().bootstrap()
  app.use(router)
  await router.isReady()
  app.mount('#app')
}

void start()
