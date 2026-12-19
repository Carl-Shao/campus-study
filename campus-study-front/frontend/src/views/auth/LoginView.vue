<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ApiError, ERRNO, messageOf } from '@/api/errors'
import { message } from '@/ui/discrete'
import SeatPreview from '@/components/common/SeatPreview.vue'
import BrandLogo from '@/components/common/BrandLogo.vue'
import { animateEntrance } from '@/composables/useEntrance'
import { STATE_META } from '@/utils/seatState'

const props = defineProps<{ mode?: 'login' | 'register' }>()
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const isRegister = computed(() => props.mode === 'register')
const form = reactive({ username: (route.query.u as string) ?? '', password: '', confirm: '' })
const busy = ref(false)
const error = ref('')

// 与后端 AccountService.register 的校验保持一致
const usernameOk = (s: string) => /^[A-Za-z0-9_]{3,32}$/.test(s)
const passwordOk = (s: string) => s.length >= 8 && new TextEncoder().encode(s).length <= 72

const problem = computed(() => {
  if (!isRegister.value) return form.username && form.password ? '' : '请输入用户名和密码'
  if (!usernameOk(form.username)) return '用户名需为 3–32 位字母、数字或下划线'
  if (!passwordOk(form.password)) return '密码至少 8 位，且不超过 72 字节'
  if (form.password !== form.confirm) return '两次输入的密码不一致'
  return ''
})

async function submit() {
  error.value = ''
  if (problem.value) {
    error.value = problem.value
    return
  }
  busy.value = true
  try {
    if (isRegister.value) {
      await auth.register(form.username, form.password)
      message.success('注册成功，请登录')
      await router.replace({ name: 'login', query: { u: form.username } })
      form.password = form.confirm = ''
    } else {
      await auth.login(form.username, form.password)
      const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
      // 重定向目标必须是站内路径，且角色允许；不允许就回首页
      await router.replace(redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : auth.homePath)
    }
  } catch (e) {
    // 登录接口的 401 在后端文案是“请重新登录”，这里换成用户能理解的说法
    error.value = !isRegister.value && e instanceof ApiError && e.status === 401 ? '用户名或密码错误' : messageOf(e)
    if (e instanceof ApiError && e.errno === ERRNO.NETWORK) error.value = '无法连接服务，请确认网关已启动'
  } finally {
    busy.value = false
  }
}
const legend = ['free', 'occupied', 'maintenance', 'mine'] as const

const rootRef = ref<HTMLElement | null>(null)
onMounted(() => animateEntrance(rootRef.value))
</script>

<template>
  <div class="auth" ref="rootRef">
    <section class="hero">
      <div class="brand" data-animate><BrandLogo :size="32" /><strong>校园自习座位预约</strong></div>
      <div class="hero-body" data-animate>
        <h1>选楼层，挑时段，<br />点一下就有座。</h1>
        <p>图书馆与教学楼的每个座位都能在平面图或三维楼体里直接选择。到点签到入座，超时未到自动释放。</p>
        <SeatPreview />
        <ul class="legend">
          <li v-for="k in legend" :key="k"><i :style="{ background: STATE_META[k].color }" />{{ STATE_META[k].label }}</li>
        </ul>
      </div>
    </section>

    <section class="form-side">
      <form class="card" data-animate @submit.prevent="submit">
        <div class="tabs">
          <router-link :to="{ name: 'login' }" :class="{ on: !isRegister }">登录</router-link>
          <router-link :to="{ name: 'register' }" :class="{ on: isRegister }">注册</router-link>
        </div>
        <h2>{{ isRegister ? '创建学生账号' : '欢迎回来' }}</h2>
        <p class="sub">{{ isRegister ? '注册后信用分为 100，按时签到才能保持良好记录。' : '使用学号或你注册的用户名登录。' }}</p>

        <label>用户名</label>
        <n-input v-model:value="form.username" size="large" placeholder="3–32 位字母、数字或下划线" :maxlength="32" autofocus />
        <label>密码</label>
        <n-input v-model:value="form.password" size="large" type="password" show-password-on="click" :placeholder="isRegister ? '至少 8 位' : '请输入密码'" />
        <template v-if="isRegister">
          <label>确认密码</label>
          <n-input v-model:value="form.confirm" size="large" type="password" show-password-on="click" placeholder="再输入一次" />
        </template>

        <div class="error" role="alert">{{ error }}</div>
        <n-button attr-type="submit" type="primary" size="large" block :loading="busy" :disabled="busy">
          {{ isRegister ? '注册' : '登录' }}
        </n-button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.auth {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
}
.hero {
  padding: 36px 56px;
  display: flex;
  flex-direction: column;
  background: radial-gradient(ellipse at 40% 40%, #f3efe6 0%, var(--bg) 55%, var(--panel) 100%);
  border-right: 1px solid var(--line);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand strong {
  font: 700 14px var(--font-display);
  letter-spacing: 0.04em;
}
.hero-body {
  margin: auto 0;
  max-width: 560px;
}
h1 {
  font: 800 38px/1.25 var(--font-display);
  letter-spacing: -0.04em;
  margin: 0 0 14px;
}
.hero p {
  margin: 0 0 30px;
  color: var(--muted);
  line-height: 1.8;
  max-width: 480px;
}
.legend {
  list-style: none;
  display: flex;
  gap: 18px;
  padding: 0;
  margin: 22px 0 0;
  font-size: 12px;
  color: #aeb4be;
}
.legend li {
  display: flex;
  align-items: center;
  gap: 7px;
}
.legend i {
  width: 9px;
  height: 9px;
  border-radius: 50%;
}
.form-side {
  display: grid;
  place-items: center;
  padding: 32px;
  background: var(--bg);
}
.card {
  width: 380px;
}
.tabs {
  display: inline-flex;
  padding: 4px;
  background: var(--panel-2);
  border: 1px solid var(--line);
  border-radius: 11px;
  margin-bottom: 26px;
}
.tabs a {
  padding: 8px 24px;
  border-radius: 7px;
  color: var(--muted);
  font-size: 13px;
}
.tabs a.on {
  background: var(--panel-3);
  color: var(--gold-deep);
}
h2 {
  margin: 0;
  font: 700 22px var(--font-display);
  letter-spacing: -0.03em;
}
.sub {
  margin: 6px 0 22px;
  color: var(--muted);
  font-size: 13px;
}
label {
  display: block;
  margin: 14px 0 6px;
  font-size: 12.5px;
  color: var(--text-2);
}
.error {
  min-height: 40px;
  padding-top: 12px;
  font-size: 12.5px;
  color: #b03040;
}
</style>
