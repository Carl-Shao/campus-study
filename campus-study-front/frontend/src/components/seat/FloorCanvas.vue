<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { Seat } from '@/api/types'
import { LAYOUT_LABEL, rectD, rectW, type BuildingModel, type FloorModel, type RoomModel } from '@/utils/building'
import { visualColor, type SeatVisual } from '@/utils/seatState'

const props = defineProps<{
  building: BuildingModel
  floor: FloorModel
  visuals: Map<number, SeatVisual>
  heatMode?: boolean
  activeRoomId?: number | null
}>()

const emit = defineEmits<{
  'seat-click': [seat: Seat]
  'seat-hover': [seat: Seat | null, x: number, y: number]
  'room-click': [room: RoomModel]
}>()

const FONT = "'DM Sans','PingFang SC','Microsoft YaHei',sans-serif"
const host = ref<HTMLDivElement>()
const canvas = ref<HTMLCanvasElement>()

// 视图状态：zoom=1 表示整层恰好放进可视区域；pan 是视图中心相对楼栋中心的世界坐标偏移
const view = { zoom: 1, px: 0, pz: 0 }
const target = { zoom: 1, px: 0, pz: 0 }
let fit = 10
let W = 0
let H = 0
let raf = 0
let animRaf = 0
let hover: Seat | null = null
let drag: { x: number; y: number; px: number; pz: number; moved: boolean } | null = null

// 舞台四周被浮层占用的区域（标题/图例、工具栏、楼层切换），地图在剩余区域内居中
const INSET = { top: 128, bottom: 84, left: 28, right: 96 }

function layout() {
  const b = props.building.bounds
  const aw = Math.max(200, W - INSET.left - INSET.right)
  const ah = Math.max(200, H - INSET.top - INSET.bottom)
  fit = Math.min(aw / rectW(b), ah / rectD(b))
}
const scale = () => fit * view.zoom
const centre = () => {
  const b = props.building.bounds
  return { x: (b.x0 + b.x1) / 2, z: (b.z0 + b.z1) / 2 }
}
const areaC = () => ({ x: INSET.left + (W - INSET.left - INSET.right) / 2, y: INSET.top + (H - INSET.top - INSET.bottom) / 2 })

function toWorld(sx: number, sy: number) {
  const c = centre()
  const a = areaC()
  const k = scale()
  return { x: (sx - a.x) / k + c.x + view.px, z: (sy - a.y) / k + c.z + view.pz }
}

function schedule() {
  if (!raf) raf = requestAnimationFrame(() => ((raf = 0), draw()))
}

function animate() {
  animRaf = 0
  const dz = target.zoom - view.zoom
  const dx = target.px - view.px
  const dy = target.pz - view.pz
  if (Math.abs(dz) < 0.002 && Math.abs(dx) < 0.01 && Math.abs(dy) < 0.01) {
    Object.assign(view, target)
    draw()
    return
  }
  view.zoom += dz * 0.22
  view.px += dx * 0.22
  view.pz += dy * 0.22
  draw()
  animRaf = requestAnimationFrame(animate)
}
function go(t: Partial<typeof target>) {
  Object.assign(target, t)
  target.zoom = Math.max(0.6, Math.min(5, target.zoom))
  if (!animRaf) animRaf = requestAnimationFrame(animate)
}

function resetView() {
  go({ zoom: 1, px: 0, pz: 0 })
}
function zoomBy(f: number) {
  go({ zoom: target.zoom * f })
}
function focusRoom(r: RoomModel) {
  const c = centre()
  const k = Math.min(4, (Math.min(W - INSET.left - INSET.right, H - INSET.top - INSET.bottom) * 0.9) / Math.max(rectW(r.rect), rectD(r.rect)) / fit)
  go({ zoom: Math.max(1.2, k), px: r.cx - c.x, pz: r.cz - c.z })
}
defineExpose({ resetView, zoomBy, focusRoom })

/* ─────────────── 绘制 ─────────────── */

function draw() {
  const cv = canvas.value
  if (!cv || !W) return
  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  if (cv.width !== Math.round(W * dpr) || cv.height !== Math.round(H * dpr)) {
    cv.width = Math.round(W * dpr)
    cv.height = Math.round(H * dpr)
  }
  const ctx = cv.getContext('2d')!
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  ctx.clearRect(0, 0, W, H)
  layout()

  const k = scale()
  const c = centre()
  const a = areaC()
  const lw = (v: number) => v / k
  const fnt = (px: number, wt: number) => `${wt} ${px / k}px ${FONT}`

  ctx.save()
  ctx.translate(a.x, a.y)
  ctx.scale(k, k)
  ctx.translate(-(c.x + view.px), -(c.z + view.pz))
  ctx.textBaseline = 'middle'

  const b = props.building.bounds
  // 楼层底板
  ctx.fillStyle = '#fffff0'
  ctx.strokeStyle = '#ddd3b8'
  ctx.lineWidth = lw(1.5)
  ctx.beginPath()
  ctx.roundRect(b.x0, b.z0, rectW(b), rectD(b), 0.9)
  ctx.fill()
  ctx.stroke()
  ctx.strokeStyle = 'rgba(150,130,90,0.10)'
  ctx.lineWidth = lw(1)
  for (let x = Math.ceil(b.x0 / 2) * 2; x < b.x1; x += 2) {
    ctx.beginPath()
    ctx.moveTo(x, b.z0)
    ctx.lineTo(x, b.z1)
    ctx.stroke()
  }
  // 入口（只在首层）
  if (props.floor.level === props.building.floors[0].level) {
    const mx = (b.x0 + b.x1) / 2
    ctx.strokeStyle = '#d9b879'
    ctx.lineWidth = lw(3.5)
    ctx.beginPath()
    ctx.moveTo(mx - 1.8, b.z1)
    ctx.lineTo(mx + 1.8, b.z1)
    ctx.stroke()
    ctx.fillStyle = '#a8843f'
    ctx.font = fnt(10, 700)
    ctx.textAlign = 'center'
    ctx.fillText('入口', mx, b.z1 - 1)
  }

  // 房间
  for (const r of props.floor.rooms) {
    const on = r.id === props.activeRoomId
    const w = rectW(r.rect)
    const d = rectD(r.rect)
    ctx.beginPath()
    ctx.roundRect(r.rect.x0, r.rect.z0, w, d, 0.5)
    ctx.fillStyle = r.enabled ? r.rug + (on ? 'a6' : '59') : '#d8d2c4aa'
    ctx.fill()
    ctx.strokeStyle = r.accent + (on ? 'cc' : '55')
    ctx.lineWidth = lw(on ? 1.8 : 1.2)
    ctx.stroke()
    // 门
    ctx.strokeStyle = '#d9b879'
    ctx.lineWidth = lw(3)
    ctx.beginPath()
    ctx.moveTo(r.door.x - 1.1, r.door.z)
    ctx.lineTo(r.door.x + 1.1, r.door.z)
    ctx.stroke()
    // 讲台黑板
    if (r.board) {
      const bd = r.board
      ctx.fillStyle = '#2f4a3f'
      ctx.strokeStyle = '#5b7a6a'
      ctx.lineWidth = lw(1)
      const bw = bd.vertical ? bd.d : bd.w
      const bh = bd.vertical ? bd.w : bd.d
      ctx.fillRect(bd.x - bw / 2, bd.z - bh / 2, bw, bh)
      ctx.strokeRect(bd.x - bw / 2, bd.z - bh / 2, bw, bh)
    }
    // 标签药丸
    const text = r.enabled ? `${r.room} · ${LAYOUT_LABEL[r.layout]}` : `${r.room} · 未开放`
    ctx.font = fnt(10, 700)
    const pw = ctx.measureText(text).width + 0.8
    // 标签放在房间上沿外侧，不会被座位/黑板压住
    const px0 = r.rect.x0
    const py = r.rect.z0 - 0.75
    ctx.fillStyle = r.accent + (on ? '40' : '22')
    ctx.beginPath()
    ctx.roundRect(px0, py - 0.45, pw, 0.9, 0.45)
    ctx.fill()
    ctx.fillStyle = r.accent
    ctx.textAlign = 'left'
    ctx.fillText(text, px0 + 0.4, py)
  }

  // 桌子
  for (const r of props.floor.rooms) {
    for (const dk of r.desks) {
      ctx.shadowColor = 'rgba(80,65,35,0.18)'
      ctx.shadowBlur = 10
      ctx.shadowOffsetY = 3
      ctx.fillStyle = '#f6efdb'
      ctx.strokeStyle = '#a68f5f'
      ctx.lineWidth = lw(1)
      ctx.beginPath()
      if (dk.shape === 'round') ctx.arc(dk.x, dk.z, dk.r, 0, 7)
      else {
        ctx.save()
        ctx.translate(dk.x, dk.z)
        ctx.rotate(dk.angle)
        ctx.roundRect(-dk.w / 2, -dk.d / 2, dk.w, dk.d, 0.2)
        ctx.restore()
      }
      ctx.fill()
      ctx.stroke()
      ctx.shadowColor = 'transparent'
      ctx.shadowBlur = 0
      ctx.shadowOffsetY = 0
      if (dk.power && dk.shape === 'rect') {
        ctx.save()
        ctx.translate(dk.x, dk.z)
        ctx.rotate(dk.angle)
        ctx.fillStyle = '#d9a441'
        ctx.fillRect(-dk.w * 0.45, -0.04, dk.w * 0.9, 0.08)
        ctx.restore()
      }
    }
  }

  // 座位（椅子造型）
  const hs = hover
  for (const r of props.floor.rooms) {
    for (const s of r.seats) {
      const v = props.visuals.get(s.id)
      const sel = v?.state === 'selected'
      const mine = v?.state === 'mine'
      ctx.save()
      ctx.globalAlpha = v?.dim ? 0.22 : 1
      ctx.translate(s.posX, s.posY)
      ctx.rotate(-s.rotation)
      ctx.fillStyle = visualColor(v, !!props.heatMode)
      if (sel) {
        ctx.shadowColor = '#fff0c7'
        ctx.shadowBlur = 14
      }
      ctx.beginPath()
      ctx.roundRect(-0.4, -0.54, 0.8, 0.22, 0.11)
      ctx.fill()
      ctx.beginPath()
      ctx.roundRect(-0.38, -0.28, 0.76, 0.74, 0.2)
      ctx.fill()
      ctx.shadowBlur = 0
      ctx.strokeStyle = sel ? '#8a6d3b' : mine ? '#4a7fb5' : '#171a20'
      ctx.lineWidth = lw(sel || mine ? 1.6 : 0.8)
      ctx.stroke()
      if (!props.heatMode && !sel && !mine) {
        if (v?.state === 'maintenance') {
          ctx.strokeStyle = '#171a20'
          ctx.lineWidth = lw(1.4)
          ctx.beginPath()
          ctx.moveTo(-0.2, -0.08)
          ctx.lineTo(0.2, 0.28)
          ctx.moveTo(0.2, -0.08)
          ctx.lineTo(-0.2, 0.28)
          ctx.stroke()
        } else if (v?.state === 'occupied') {
          ctx.globalAlpha *= 0.55
          ctx.fillStyle = '#171a20'
          ctx.beginPath()
          ctx.arc(0, 0.1, 0.14, 0, 7)
          ctx.fill()
        }
      }
      ctx.restore()
      if (s === hs) {
        ctx.strokeStyle = '#8a6d3b'
        ctx.lineWidth = lw(1.5)
        ctx.beginPath()
        ctx.arc(s.posX, s.posY, 0.8, 0, 7)
        ctx.stroke()
      }
      if (k >= 26 && !v?.dim && (v?.state === 'free' || sel || mine)) {
        ctx.fillStyle = '#171a20d0'
        ctx.font = fnt(8, 700)
        ctx.textAlign = 'center'
        ctx.fillText(String(Number(s.label)), s.posX, s.posY + 0.02)
      }
    }
  }
  ctx.restore()
}

/* ─────────────── 交互 ─────────────── */

function hitSeat(e: PointerEvent): Seat | null {
  const r = canvas.value!.getBoundingClientRect()
  const p = toWorld(e.clientX - r.left, e.clientY - r.top)
  let best: Seat | null = null
  let m = 0.75
  for (const room of props.floor.rooms)
    for (const s of room.seats) {
      const d = Math.hypot(p.x - s.posX, p.z - s.posY)
      if (d < m) {
        best = s
        m = d
      }
    }
  return best
}

function hitRoom(e: PointerEvent): RoomModel | null {
  const r = canvas.value!.getBoundingClientRect()
  const p = toWorld(e.clientX - r.left, e.clientY - r.top)
  return props.floor.rooms.find((x) => p.x >= x.rect.x0 && p.x <= x.rect.x1 && p.z >= x.rect.z0 && p.z <= x.rect.z1) ?? null
}

function onDown(e: PointerEvent) {
  drag = { x: e.clientX, y: e.clientY, px: view.px, pz: view.pz, moved: false }
  canvas.value!.setPointerCapture(e.pointerId)
}
function onMove(e: PointerEvent) {
  if (!drag) {
    const s = hitSeat(e)
    canvas.value!.style.cursor = s ? 'pointer' : 'grab'
    if (s !== hover) {
      hover = s
      schedule()
    }
    emit('seat-hover', s, e.clientX, e.clientY)
    return
  }
  const dx = e.clientX - drag.x
  const dy = e.clientY - drag.y
  if (Math.abs(dx) + Math.abs(dy) > 3) drag.moved = true
  if (drag.moved) {
    const k = scale()
    view.px = target.px = drag.px - dx / k
    view.pz = target.pz = drag.pz - dy / k
    schedule()
  }
}
function onUp(e: PointerEvent) {
  if (!drag) return
  if (!drag.moved) {
    const s = hitSeat(e)
    if (s) emit('seat-click', s)
    else {
      const r = hitRoom(e)
      if (r) emit('room-click', r)
    }
  }
  drag = null
}
function onLeave() {
  if (hover) {
    hover = null
    schedule()
  }
  emit('seat-hover', null, 0, 0)
}
function onWheel(e: WheelEvent) {
  e.preventDefault()
  const r = canvas.value!.getBoundingClientRect()
  const sx = e.clientX - r.left
  const sy = e.clientY - r.top
  const before = toWorld(sx, sy)
  const z = Math.max(0.6, Math.min(5, view.zoom * (e.deltaY < 0 ? 1.12 : 0.89)))
  view.zoom = target.zoom = z
  const after = toWorld(sx, sy)
  view.px = target.px = view.px + (before.x - after.x)
  view.pz = target.pz = view.pz + (before.z - after.z)
  schedule()
}

let ro: ResizeObserver | undefined
onMounted(() => {
  ro = new ResizeObserver(() => {
    const r = host.value!.getBoundingClientRect()
    W = r.width
    H = r.height
    schedule()
  })
  ro.observe(host.value!)
  canvas.value!.addEventListener('wheel', onWheel, { passive: false })
})
onBeforeUnmount(() => {
  ro?.disconnect()
  cancelAnimationFrame(raf)
  cancelAnimationFrame(animRaf)
  canvas.value?.removeEventListener('wheel', onWheel)
})

watch(() => [props.visuals, props.heatMode, props.activeRoomId], schedule)
watch(
  () => props.floor.name,
  () => {
    hover = null
    resetView()
    schedule()
  }
)
watch(() => props.building.geomKey, () => {
  resetView()
  schedule()
})
</script>

<template>
  <div ref="host" class="host">
    <canvas ref="canvas" @pointerdown="onDown" @pointermove="onMove" @pointerup="onUp" @pointerleave="onLeave" />
  </div>
</template>

<style scoped>
.host {
  position: absolute;
  inset: 0;
}
canvas {
  width: 100%;
  height: 100%;
  display: block;
  touch-action: none;
}
</style>
