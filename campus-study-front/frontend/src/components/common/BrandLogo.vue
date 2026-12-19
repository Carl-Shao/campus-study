<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 32 })
</script>

<template>
  <svg
    class="brand-logo"
    :width="size"
    :height="size"
    viewBox="0 0 64 64"
    role="img"
    aria-label="图书馆与教学楼"
  >
    <!-- 建筑：屋檐、横梁与立柱 -->
    <path d="M32 9 L53 20 H11 Z" fill="#b89b65" />
    <rect x="11" y="22" width="42" height="3" fill="#b89b65" />
    <rect x="15" y="27" width="4" height="11" fill="#d9b879" opacity="0.85" />
    <rect x="24" y="27" width="4" height="11" fill="#d9b879" opacity="0.85" />
    <rect x="36" y="27" width="4" height="11" fill="#d9b879" opacity="0.85" />
    <rect x="45" y="27" width="4" height="11" fill="#d9b879" opacity="0.85" />
    <!-- 打开的书 -->
    <path
      d="M32 42 C27 37.5 19.5 36.5 12 38.5 V52 C19.5 50.5 27 51.5 32 56 C37 51.5 44.5 50.5 52 52 V38.5 C44.5 36.5 37 37.5 32 42 Z"
      fill="#1d2129"
      stroke="#d9b879"
      stroke-width="2.5"
      stroke-linejoin="round"
    />
    <path d="M32 42 V56" stroke="#d9b879" stroke-width="2" />
    <path d="M17 43 C20.5 42.3 24 43 27.5 44.8" fill="none" stroke="#9aa3b2" stroke-width="2" stroke-linecap="round" />
    <path d="M17 47.5 C20.5 46.8 24 47.5 27.5 49.3" fill="none" stroke="#9aa3b2" stroke-width="2" stroke-linecap="round" />
    <path d="M47 43 C43.5 42.3 40 43 36.5 44.8" fill="none" stroke="#9aa3b2" stroke-width="2" stroke-linecap="round" />
    <path d="M47 47.5 C43.5 46.8 40 47.5 36.5 49.3" fill="none" stroke="#9aa3b2" stroke-width="2" stroke-linecap="round" />
  </svg>
</template>

<style scoped>
.brand-logo {
  display: block;
  flex-shrink: 0;
}
</style>
