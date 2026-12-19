<script setup lang="ts">
import { computed, defineAsyncComponent, ref } from 'vue'
import type { Seat } from '@/api/types'
import type { BuildingModel, RoomModel } from '@/utils/building'
import { HEAT_GRADIENT, STATE_META, visualColor, type SeatVisual } from '@/utils/seatState'
import FloorCanvas from './FloorCanvas.vue'

const BuildingScene = defineAsyncComponent(() => import('./BuildingScene.vue'))

export interface SeatTip {
  title: string
  lines: string[]
}

const props = withDefaults(
  defineProps<{
    building: BuildingModel
    floor: string
    mode: '2d' | '3d'
    visuals: Map<number, SeatVisual>
    heatMode?: boolean
    activeRoomId?: number | null
    title: string
    subtitle?: string
    /** 悬浮提示内容 */
    tipFor: (seat: Seat) => SeatTip
    /** 楼层按钮下方的小字，如“12 空” */
    floorBadge?: (floorName: string) => string
    /** 楼层小字颜色，默认绿色（空闲）；管理页用橙色表示保修 */
    badgeColor?: string
    legend?: { label: string; color: string }[]
  }>(),
  { heatMode: false, activeRoomId: null, badgeColor: '#4e9a6d' }
)
const emit = defineEmits<{
  'update:floor': [name: string]
  'update:mode': [mode: '2d' | '3d']
  'seat-click': [seat: Seat]
  'room-click': [room: RoomModel]
}>()

const canvas2d = ref<InstanceType<typeof FloorCanvas>>()
const scene3d = ref<{ reset: () => void; dolly: (f: number) => void }>()
const stageEl = ref<HTMLElement>()
const viewAll = ref(true)

const floorModel = computed(() => props.building.floors.find((f) => f.name === props.floor) ?? props.building.floors[0])
const floorsDesc = computed(() => [...props.building.floors].reverse())

const defaultLegend = (['free', 'maintenance', 'occupied', 'mine', 'selected'] as const).map((k) => ({
  label: STATE_META[k].label,
  color: STATE_META[k].color
}))
const legendItems = computed(() => props.legend ?? defaultLegend)

const tip = ref<{ x: number; y: number; data: SeatTip; color: string } | null>(null)
function onHover(seat: Seat | null, cx: number, cy: number) {
  if (!seat) {
    tip.value = null
    return
  }
  const r = stageEl.value!.getBoundingClientRect()
  tip.value = {
    x: Math.min(cx - r.left + 14, r.width - 230),
    y: Math.min(cy - r.top + 14, r.height - 110),
    data: props.tipFor(seat),
    color: visualColor(props.visuals.get(seat.id), props.heatMode)
  }
}

function pickFloor(name: string) {
  if (props.mode === '3d') viewAll.value = false
  emit('update:floor', name)
}
function setMode(m: '2d' | '3d') {
  tip.value = null
  emit('update:mode', m)
}
const reset = () => (props.mode === '2d' ? canvas2d.value?.resetView() : scene3d.value?.reset())
const zoom = (f: number) => (props.mode === '2d' ? canvas2d.value?.zoomBy(f) : scene3d.value?.dolly(1 / f))

defineExpose({ focusRoom: (r: RoomModel) => canvas2d.value?.focusRoom(r), reset })
</script>

<template>
  <section ref="stageEl" class="stage">
    <FloorCanvas
      v-show="mode === '2d'"
      ref="canvas2d"
      :building="building"
      :floor="floorModel"
      :visuals="visuals"
      :heat-mode="heatMode"
      :active-room-id="activeRoomId"
      @seat-click="emit('seat-click', $event)"
      @seat-hover="onHover"
      @room-click="emit('room-click', $event)"
    />
    <BuildingScene
      v-if="mode === '3d'"
      ref="scene3d"
      :building="building"
      :floor="floorModel.name"
      :view-all="viewAll"
      :visuals="visuals"
      :heat-mode="heatMode"
      :active-room-id="activeRoomId"
      :active="mode === '3d'"
      @seat-click="emit('seat-click', $event)"
      @seat-hover="onHover"
    />

    <div class="head">
      <h1>{{ title }}</h1>
      <p v-if="subtitle">{{ subtitle }}</p>
    </div>

    <div class="mode-switch">
      <button :class="{ active: mode === '2d' }" @click="setMode('2d')"><span>▦</span>2D 平面图</button>
      <button :class="{ active: mode === '3d' }" @click="setMode('3d')"><span>◇</span>3D 全楼</button>
    </div>

    <div class="legend">
      <template v-if="heatMode">
        <div class="heat"><span>低</span><i :style="{ background: HEAT_GRADIENT }" /><span>高</span></div>
        <div class="legend-item"><i class="swatch" :style="{ background: STATE_META.closed.color }" />无数据</div>
      </template>
      <div v-for="l in legendItems" v-else :key="l.label" class="legend-item">
        <i class="swatch" :style="{ background: l.color }" />{{ l.label }}
      </div>
    </div>

    <div class="floor-switch">
      <button v-if="mode === '3d'" :class="{ on: viewAll }" @click="viewAll = true"><b>全楼</b></button>
      <button
        v-for="f in floorsDesc"
        :key="f.name"
        :class="{ on: !(mode === '3d' && viewAll) && f.name === floor }"
        @click="pickFloor(f.name)"
      >
        <b>{{ f.name }}</b>
        <small v-if="floorBadge" :style="{ color: badgeColor }">{{ floorBadge(f.name) }}</small>
      </button>
    </div>

    <div class="tools">
      <button class="tool" @click="reset">↺ &nbsp;重置视角</button>
      <slot name="tools" />
    </div>
    <div class="zoom">
      <button aria-label="放大" @click="zoom(1.2)">+</button>
      <button aria-label="缩小" @click="zoom(1 / 1.2)">−</button>
    </div>
    <div class="hint">
      {{ mode === '2d' ? '拖动平移 · 滚轮缩放 · 点击选座' : '拖动旋转 · 滚轮缩放 · 点击选座' }} · 右侧切换楼层
    </div>

    <div v-if="tip" class="tip" :style="{ left: tip.x + 'px', top: tip.y + 'px' }">
      <strong>{{ tip.data.title }}</strong>
      <div v-for="(l, i) in tip.data.lines" :key="i"><i v-if="i === 0" class="st" :style="{ background: tip.color }" />{{ l }}</div>
    </div>
  </section>
</template>

<style scoped>
.stage {
  position: relative;
  min-width: 0;
  min-height: 0;
  height: 100%;
  background: radial-gradient(ellipse at 50% 44%, #fffff7 0%, #fdfaf0 55%, #f7f0dd 100%);
  overflow: hidden;
}
.head {
  position: absolute;
  top: 24px;
  left: 28px;
  pointer-events: none;
}
.head h1 {
  font: 700 25px var(--font-display);
  margin: 0 0 4px;
  letter-spacing: -0.04em;
}
.head p {
  font-size: 12.5px;
  color: var(--muted);
  margin: 0;
}
.mode-switch {
  position: absolute;
  top: 24px;
  left: 50%;
  transform: translateX(-50%);
  display: flex;
  padding: 4px;
  background: rgba(255, 255, 255, 0.88);
  border: 1px solid var(--line-2);
  border-radius: 11px;
  box-shadow: 0 8px 28px rgba(60, 50, 20, 0.12);
  z-index: 2;
}
.mode-switch button {
  padding: 9px 18px;
  border-radius: 7px;
  color: var(--muted);
  font-size: 12.5px;
}
.mode-switch button.active {
  background: var(--panel-3);
  color: var(--gold-deep);
  box-shadow: 0 2px 8px rgba(60, 50, 20, 0.12);
}
.mode-switch button span {
  margin-right: 7px;
  color: var(--gold);
}
.legend {
  position: absolute;
  top: 88px;
  left: 28px;
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  align-items: center;
  pointer-events: none;
}
.legend-item,
.heat {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: var(--muted);
}
.heat i {
  width: 120px;
  height: 7px;
  border-radius: 4px;
}
.swatch {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.floor-switch {
  position: absolute;
  right: 22px;
  top: 50%;
  transform: translateY(-58%);
  display: flex;
  flex-direction: column;
  gap: 6px;
  z-index: 2;
}
.floor-switch button {
  width: 52px;
  padding: 7px 0 6px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid var(--line-2);
  color: var(--text-2);
  backdrop-filter: blur(10px);
  transition: 0.15s;
  line-height: 1.25;
}
.floor-switch button b {
  display: block;
  font: 700 12.5px var(--font-display);
}
.floor-switch button small {
  display: block;
  font-size: 10px;
  color: var(--free);
}
.floor-switch button:hover {
  border-color: #8e7956;
  color: #fff;
}
.floor-switch button.on {
  border-color: #b89b65;
  color: var(--gold-deep);
  background: var(--gold-bg);
}
.tools {
  position: absolute;
  left: 25px;
  bottom: 24px;
  display: flex;
  gap: 8px;
  z-index: 2;
}
:slotted(.tool),
.tool {
  height: 38px;
  padding: 0 14px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid var(--line-2);
  border-radius: 9px;
  color: var(--text-2);
  font-size: 12px;
  backdrop-filter: blur(10px);
}
:slotted(.tool:hover),
.tool:hover {
  border-color: #8e7956;
  color: var(--text);
}
:slotted(.tool.on) {
  border-color: #b89b65;
  color: var(--gold-deep);
  background: var(--gold-bg);
}
.zoom {
  position: absolute;
  right: 22px;
  bottom: 24px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  z-index: 2;
}
.zoom button {
  width: 36px;
  height: 36px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid var(--line-2);
  font-size: 17px;
  color: var(--text-2);
}
.zoom button:hover {
  border-color: #8e7956;
}
.hint {
  position: absolute;
  bottom: 31px;
  left: 50%;
  transform: translateX(-50%);
  font-size: 11px;
  color: var(--muted);
  white-space: nowrap;
  pointer-events: none;
}
.tip {
  position: absolute;
  z-index: 3;
  pointer-events: none;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid var(--line-2);
  border-radius: 8px;
  padding: 9px 12px;
  box-shadow: var(--shadow-pop);
  font-size: 11.5px;
  line-height: 1.65;
  color: var(--text-2);
  max-width: 240px;
}
.tip strong {
  display: block;
  color: var(--gold-deep);
  font-size: 12.5px;
}
.st {
  display: inline-block;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  margin-right: 6px;
}
</style>
