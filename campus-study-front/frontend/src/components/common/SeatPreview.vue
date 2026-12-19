<script setup lang="ts">
/** 登录页的装饰图：一小块自习室平面图，座位状态用与真实地图相同的配色 */
const rows = 5
const cols = 10
const state = (r: number, c: number) => {
  const h = (r * 31 + c * 17 + 7) % 11
  return h < 3 ? 'var(--occupied)' : h === 3 ? 'var(--repair)' : h === 4 ? 'var(--mine)' : 'var(--free)'
}
</script>

<template>
  <svg viewBox="0 0 520 330" class="preview" aria-hidden="true">
    <rect x="6" y="6" width="508" height="318" rx="22" fill="#14181d" stroke="#2f353e" stroke-width="2" />
    <g v-for="r in rows" :key="r">
      <rect :x="40" :y="28 + (r - 1) * 58 + 17" :width="440" height="16" rx="6" fill="#2b3038" stroke="#454d58" />
      <g v-for="c in cols" :key="c">
        <rect :x="46 + (c - 1) * 44" :y="28 + (r - 1) * 58" width="32" height="14" rx="6" :fill="state(r, c)" />
        <rect :x="46 + (c - 1) * 44" :y="28 + (r - 1) * 58 + 40" width="32" height="14" rx="6" :fill="state(r + 3, c + 5)" />
      </g>
    </g>
  </svg>
</template>

<style scoped>
.preview {
  width: 100%;
  height: auto;
  filter: drop-shadow(0 18px 40px #0009);
}
</style>
