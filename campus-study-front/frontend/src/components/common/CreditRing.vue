<script setup lang="ts">
import { computed } from 'vue'
import { BLACKLIST_BELOW, CREDIT_COLOR, creditLevel } from '@/utils/credit'

const props = defineProps<{ credit: number; blocked: boolean; size?: number }>()
const R = 54
const C = 2 * Math.PI * R
const level = computed(() => creditLevel(props.credit, props.blocked))
const dash = computed(() => `${(Math.max(0, Math.min(100, props.credit)) / 100) * C} ${C}`)
// 60 分处的刻度（拉黑线），圆环从 12 点钟方向顺时针
const tick = computed(() => {
  const a = (BLACKLIST_BELOW / 100) * 2 * Math.PI - Math.PI / 2
  return { x1: 70 + Math.cos(a) * (R - 8), y1: 70 + Math.sin(a) * (R - 8), x2: 70 + Math.cos(a) * (R + 8), y2: 70 + Math.sin(a) * (R + 8) }
})
</script>

<template>
  <div class="ring" :style="{ width: (size ?? 160) + 'px', height: (size ?? 160) + 'px' }">
    <svg viewBox="0 0 140 140">
      <circle cx="70" cy="70" :r="R" fill="none" stroke="#262b33" stroke-width="10" />
      <circle cx="70" cy="70" :r="R" fill="none" :stroke="CREDIT_COLOR[level]" stroke-width="10" stroke-linecap="round" :stroke-dasharray="dash" transform="rotate(-90 70 70)" />
      <line v-bind="tick" stroke="#e39aa2" stroke-width="2" />
    </svg>
    <div class="mid">
      <b class="num" :style="{ color: CREDIT_COLOR[level] }">{{ credit }}</b>
      <small>信用分</small>
    </div>
  </div>
</template>

<style scoped>
.ring {
  position: relative;
}
svg {
  width: 100%;
  height: 100%;
}
.mid {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.mid b {
  font-size: 38px;
  font-weight: 800;
  line-height: 1;
}
.mid small {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}
</style>
