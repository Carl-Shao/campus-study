<script setup lang="ts">
defineProps<{
  label: string
  value: string | number
  unit?: string
  hint?: string
  tone?: 'default' | 'green' | 'orange' | 'red' | 'blue' | 'gold'
}>()
</script>

<template>
  <div class="tile panel">
    <div class="label">{{ label }}</div>
    <div class="value num" :class="tone">
      {{ value }}<small v-if="unit">{{ unit }}</small>
    </div>
    <div v-if="hint" class="hint">{{ hint }}</div>
  </div>
</template>

<style scoped>
.tile {
  padding: 16px 18px;
  min-width: 0;
}
.label {
  font-size: 12px;
  color: var(--muted);
}
.value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  line-height: 1.1;
}
.value small {
  font-size: 13px;
  font-weight: 500;
  color: var(--muted);
  margin-left: 4px;
}
.value.green {
  color: var(--free);
}
.value.orange {
  color: var(--repair);
}
.value.red {
  color: #e39aa2;
}
.value.blue {
  color: var(--mine);
}
.value.gold {
  color: var(--gold-soft);
}
.hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--faint);
}
</style>
