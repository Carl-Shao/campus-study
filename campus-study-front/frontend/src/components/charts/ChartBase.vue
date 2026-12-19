<script setup lang="ts">
import VChart from 'vue-echarts'
import './echarts'

defineProps<{ option: Record<string, unknown>; height?: number }>()
</script>

<template>
  <VChart :option="option" :style="{ height: (height ?? 280) + 'px', width: '100%' }" autoresize />
</template>
