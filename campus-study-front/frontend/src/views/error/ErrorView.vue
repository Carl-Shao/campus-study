<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'

const props = defineProps<{ code: 403 | 404 }>()
const auth = useAuthStore()
const text = computed(() =>
  props.code === 403
    ? { title: '当前账号没有权限访问这个页面', desc: '管理功能仅对管理员开放。如需权限，请联系系统管理员。' }
    : { title: '这个页面不存在', desc: '链接可能已经过期，或者地址输入有误。' }
)
</script>

<template>
  <div class="wrap">
    <div class="code num">{{ code }}</div>
    <h1>{{ text.title }}</h1>
    <p>{{ text.desc }}</p>
    <router-link :to="auth.homePath"><n-button type="primary">回到首页</n-button></router-link>
  </div>
</template>

<style scoped>
.wrap {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
}
.code {
  font-size: 72px;
  font-weight: 800;
  color: var(--gold-deep);
  letter-spacing: -0.04em;
  line-height: 1;
}
h1 {
  margin: 10px 0 0;
  font: 700 20px var(--font-display);
}
p {
  margin: 0 0 14px;
  color: var(--muted);
}
</style>
