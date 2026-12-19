<script setup lang="ts">
/** 统一的“加载中 / 出错 / 空”占位，避免每个页面各画一套 */
defineProps<{
  loading?: boolean
  error?: string | null
  empty?: boolean
  emptyTitle?: string
  emptyText?: string
  minHeight?: number
}>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <div v-if="loading" class="state" :style="{ minHeight: (minHeight ?? 160) + 'px' }">
    <n-spin size="small" />
    <span>加载中…</span>
  </div>
  <div v-else-if="error" class="state error" :style="{ minHeight: (minHeight ?? 160) + 'px' }">
    <b>{{ error }}</b>
    <n-button size="small" secondary @click="$emit('retry')">重新加载</n-button>
  </div>
  <div v-else-if="empty" class="empty">
    <b>{{ emptyTitle ?? '暂无内容' }}</b>
    {{ emptyText }}
    <slot name="action" />
  </div>
  <slot v-else />
</template>

<style scoped>
.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--muted);
  font-size: 13px;
}
.state.error b {
  color: #e39aa2;
  font-weight: 500;
}
</style>
