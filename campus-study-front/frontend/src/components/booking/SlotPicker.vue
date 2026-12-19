<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { DAY, dayLabel, dayStart, fmtHM, fmtMD, fmtSlotRuns, parts } from '@/utils/time'

export interface SlotState {
  /** 不可选的原因；null 表示可选 */
  disabled: string | null
  /** 该时段我已经有预约（展示为已预约，不可重复选） */
  booked?: boolean
  /** 该时段不开放，不展示 */
  hidden?: boolean
}

const props = defineProps<{
  /** 未来七天全部整点时段 */
  slots: number[]
  now: number
  modelValue: number[]
  stateOf: (slot: number) => SlotState
  max: number
}>()
const emit = defineEmits<{ 'update:modelValue': [slots: number[]]; limit: [] }>()

const days = computed(() => {
  const set = new Map<number, number>()
  for (const s of props.slots) {
    const d = dayStart(s)
    if (!set.has(d)) set.set(d, s)
  }
  return [...set.keys()]
})

const day = ref(days.value[0])
watch(
  () => props.modelValue[0],
  (s) => {
    if (s != null && dayStart(s) !== day.value && !props.modelValue.some((x) => dayStart(x) === day.value)) day.value = dayStart(s)
  },
  { immediate: true }
)
watch(days, (d) => {
  if (!d.includes(day.value)) day.value = d[0]
})

const hours = computed(() =>
  props.slots
    .filter((s) => s >= day.value && s < day.value + DAY)
    .map((slot) => ({ slot, st: props.stateOf(slot) }))
    .filter((h) => !h.st.hidden)
)

let last: number | null = null
function toggle(slot: number, e: MouseEvent) {
  const cur = new Set(props.modelValue)
  if (e.shiftKey && last != null && last !== slot) {
    // Shift 连选：把两次点击之间所有可选时段一起选上
    const [a, b] = last < slot ? [last, slot] : [slot, last]
    for (const h of hours.value) if (h.slot >= a && h.slot <= b && !h.st.disabled) cur.add(h.slot)
  } else if (cur.has(slot)) cur.delete(slot)
  else cur.add(slot)
  last = slot
  if (cur.size > props.max) {
    emit('limit')
    return
  }
  emit('update:modelValue', [...cur].sort((x, y) => x - y))
}

const summary = computed(() => (props.modelValue.length ? fmtSlotRuns(props.modelValue) : ''))
const dayCount = (d: number) => props.modelValue.filter((s) => dayStart(s) === d).length
const isToday = (d: number) => d === dayStart(props.now)
</script>

<template>
  <div>
    <div class="days">
      <button v-for="d in days" :key="d" class="day" :class="{ on: d === day }" @click="day = d">
        <b>{{ isToday(d) ? '今天' : dayLabel(d, now) }}</b>
        <small class="num">{{ fmtMD(d) }}</small>
        <i v-if="dayCount(d)" class="dot num">{{ dayCount(d) }}</i>
      </button>
    </div>

    <div v-if="hours.length" class="hours">
      <button
        v-for="h in hours"
        :key="h.slot"
        class="hour num"
        :class="{ on: modelValue.includes(h.slot), booked: h.st.booked, past: h.st.disabled && !h.st.booked }"
        :disabled="!!h.st.disabled"
        :title="h.st.disabled ?? ''"
        @click="toggle(h.slot, $event)"
      >
        {{ fmtHM(h.slot) }}
        <small v-if="h.st.booked">已预约</small>
      </button>
    </div>
    <div v-else class="empty">这一天没有开放的时段</div>

    <div class="sum">
      <span v-if="summary">已选 <b class="num">{{ modelValue.length }}</b> 个时段 · <span class="num">{{ parts(modelValue[0]).m }}/{{ parts(modelValue[0]).d }}</span> {{ summary }}</span>
      <span v-else class="faint">点击时间选择时段，可多选（Shift 连选）</span>
      <button v-if="modelValue.length" class="clear" @click="emit('update:modelValue', [])">清除</button>
    </div>
  </div>
</template>

<style scoped>
.days {
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding-bottom: 6px;
  margin-bottom: 8px;
}
.day {
  position: relative;
  flex: 0 0 auto;
  min-width: 56px;
  padding: 7px 10px;
  border-radius: 10px;
  background: var(--panel-2);
  border: 1px solid #303640;
  color: #9ba2ad;
  text-align: center;
  line-height: 1.3;
  transition: 0.15s;
}
.day b {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
}
.day small {
  font-size: 10.5px;
  color: var(--faint);
}
.day:hover {
  border-color: var(--line-3);
  color: #fff;
}
.day.on {
  border-color: var(--gold-deep);
  background: var(--gold-bg);
  color: var(--gold-soft);
}
.dot {
  position: absolute;
  top: -5px;
  right: -4px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--gold);
  color: #191813;
  font-size: 10px;
  font-weight: 800;
  font-style: normal;
  display: grid;
  place-items: center;
}
.hours {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}
.hour {
  padding: 8px 0;
  border-radius: 8px;
  background: var(--panel-2);
  border: 1px solid #303640;
  color: #c3c7ce;
  font-size: 12.5px;
  font-weight: 600;
  transition: 0.12s;
  line-height: 1.2;
}
.hour small {
  display: block;
  font-size: 9.5px;
  font-weight: 500;
  color: var(--mine);
}
.hour:hover:not(:disabled) {
  border-color: var(--line-3);
  color: #fff;
}
.hour.on {
  border-color: var(--gold-deep);
  background: var(--gold-bg);
  color: var(--gold-soft);
}
.hour:disabled {
  cursor: not-allowed;
}
.hour.past {
  opacity: 0.35;
}
.hour.booked {
  border-color: var(--blue-line);
  background: var(--blue-bg);
}
.sum {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-2);
  min-height: 22px;
}
.sum b {
  color: var(--gold-soft);
}
.clear {
  color: var(--muted);
  font-size: 12px;
}
.clear:hover {
  color: #fff;
}
.empty {
  padding: 16px;
}
</style>
