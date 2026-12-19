<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'
import { mergeGeometries } from 'three/examples/jsm/utils/BufferGeometryUtils.js'
import type { Seat } from '@/api/types'
import { rectD, rectW, type BuildingModel, type RoomModel } from '@/utils/building'
import { visualColor, type SeatVisual } from '@/utils/seatState'

const props = defineProps<{
  building: BuildingModel
  /** 当前楼层名 */
  floor: string
  /** true：显示整栋；false：只显示到当前楼层（逐层剥开） */
  viewAll: boolean
  visuals: Map<number, SeatVisual>
  heatMode?: boolean
  activeRoomId?: number | null
  /** 不可见时暂停渲染 */
  active: boolean
}>()
const emit = defineEmits<{
  'seat-click': [seat: Seat]
  'seat-hover': [seat: Seat | null, x: number, y: number]
}>()

const FH = 8
const FONT = "'DM Sans','PingFang SC','Microsoft YaHei',sans-serif"
const host = ref<HTMLDivElement>()

interface FloorGfx {
  level: number
  group: THREE.Group
  chairs: THREE.InstancedMesh
  cones: THREE.InstancedMesh
  books: THREE.InstancedMesh
  rings: THREE.InstancedMesh
  seats: Seat[]
}

let renderer: THREE.WebGLRenderer
let scene: THREE.Scene
let camera: THREE.PerspectiveCamera
let controls: OrbitControls
let content: THREE.Group
let floors: FloorGfx[] = []
let raf = 0
let builtKey = ''
const tgt = new THREE.Vector3()
const dummy = new THREE.Object3D()
const raycaster = new THREE.Raycaster()
const pointer = new THREE.Vector2()
const centre = () => ({
  x: (props.building.bounds.x0 + props.building.bounds.x1) / 2,
  z: (props.building.bounds.z0 + props.building.bounds.z1) / 2
})

/* ───── 材质与基础几何 ───── */
const M = (c: string, o: THREE.MeshStandardMaterialParameters = {}) => new THREE.MeshStandardMaterial({ color: c, roughness: 0.75, ...o })
const mats = {
  wood: M('#a5825c', { roughness: 0.6 }),
  leg: M('#8b939e'),
  frame: M('#9aa3ad'),
  wall: M('#b9c4cf', { transparent: true, opacity: 0.5 }),
  slab: M('#e3dcc9', { transparent: true, opacity: 0.65 }),
  gold: M('#b89b65', { roughness: 0.35, metalness: 0.6 }),
  board: M('#27483c', { roughness: 0.8 }),
  power: M('#e6c27a', { roughness: 0.4, metalness: 0.3 }),
  book: M('#4f6f8f', { roughness: 0.6 }),
  cone: M('#e69a4a', { emissive: '#6b3d12', roughness: 0.5 }),
  ring: new THREE.MeshBasicMaterial({ side: THREE.DoubleSide, transparent: true, opacity: 0.95 })
}
const bx = (w: number, h: number, d: number, x = 0, y = 0, z = 0) => new THREE.BoxGeometry(w, h, d).translate(x, y, z)
const geo = {
  chair: mergeGeometries([bx(0.5, 0.1, 0.5, 0, 0.48, 0), bx(0.5, 0.5, 0.08, 0, 0.8, -0.23)])!,
  frame: mergeGeometries([bx(0.08, 0.4, 0.08, 0, 0.24, 0), bx(0.44, 0.04, 0.44, 0, 0.03, 0)])!,
  book: bx(0.3, 0.05, 0.22),
  cone: new THREE.ConeGeometry(0.17, 0.42, 4),
  ring: new THREE.RingGeometry(0.55, 0.72, 28).rotateX(-Math.PI / 2),
  unit: new THREE.BoxGeometry(1, 1, 1),
  cyl: new THREE.CylinderGeometry(1, 1, 1, 36)
}

function label(text: string, size: number, color: string) {
  const c = document.createElement('canvas')
  c.width = 320
  c.height = 80
  const x = c.getContext('2d')!
  x.fillStyle = '#ffffffd9'
  x.beginPath()
  x.roundRect(4, 10, 312, 60, 30)
  x.fill()
  x.strokeStyle = color
  x.lineWidth = 2
  x.stroke()
  x.fillStyle = color
  x.font = `700 30px ${FONT}`
  x.textAlign = 'center'
  x.textBaseline = 'middle'
  x.fillText(text, 160, 41)
  const t = new THREE.CanvasTexture(c)
  t.colorSpace = THREE.SRGBColorSpace
  const s = new THREE.Sprite(new THREE.SpriteMaterial({ map: t, transparent: true, depthWrite: false }))
  s.scale.set(size, size / 4, 1)
  return s
}

function instanced(g: THREE.BufferGeometry, m: THREE.Material, mats4: THREE.Matrix4[]) {
  const im = new THREE.InstancedMesh(g, m, Math.max(1, mats4.length))
  im.count = mats4.length
  mats4.forEach((mx, i) => im.setMatrixAt(i, mx))
  im.instanceMatrix.needsUpdate = true
  return im
}
function mx(x: number, y: number, z: number, ry: number, sx: number, sy: number, sz: number) {
  dummy.position.set(x, y, z)
  dummy.rotation.set(0, ry, 0)
  dummy.scale.set(sx, sy, sz)
  dummy.updateMatrix()
  return dummy.matrix.clone()
}

/* ───── 场景构建 ───── */
function disposeContent() {
  if (!content) return
  content.traverse((o) => {
    const m = o as THREE.Mesh
    if (m.isMesh || (o as THREE.Sprite).isSprite) {
      const mat = (m as THREE.Mesh).material as THREE.Material | THREE.Material[]
      const arr = Array.isArray(mat) ? mat : [mat]
      for (const x of arr) {
        const map = (x as THREE.SpriteMaterial).map
        if (map) map.dispose()
        // 共享材质不在这里释放，Sprite 材质是独占的
        if ((o as THREE.Sprite).isSprite) x.dispose()
      }
    }
    if ((o as THREE.LineSegments).isLineSegments) {
      ;((o as THREE.LineSegments).geometry as THREE.BufferGeometry).dispose()
      ;(((o as THREE.LineSegments).material) as THREE.Material).dispose()
    }
  })
  scene.remove(content)
}

function wallsFor(r: RoomModel, g: THREE.Group) {
  const h = 2.6
  const { x0, x1, z0, z1 } = r.rect
  const add = (geom: THREE.BufferGeometry, m: THREE.Material, x: number, y: number, z: number) => {
    const mesh = new THREE.Mesh(geom, m)
    mesh.position.set(x, y, z)
    g.add(mesh)
  }
  const w = x1 - x0
  const d = z1 - z0
  const cx = (x0 + x1) / 2
  const cz = (z0 + z1) / 2
  const doorZ = r.door.z
  const farZ = r.door.side === 's' ? z0 : z1
  add(bx(w, h, 0.2), mats.wall, cx, h / 2, farZ)
  add(bx(0.2, h, d), mats.wall, x0, h / 2, cz)
  add(bx(0.2, h, d), mats.wall, x1, h / 2, cz)
  const a1 = r.door.x - 1.1
  const b0 = r.door.x + 1.1
  add(bx(a1 - x0, h, 0.2), mats.wall, (x0 + a1) / 2, h / 2, doorZ)
  add(bx(x1 - b0, h, 0.2), mats.wall, (b0 + x1) / 2, h / 2, doorZ)
  add(bx(0.12, h, 0.12), mats.gold, a1, h / 2, doorZ)
  add(bx(0.12, h, 0.12), mats.gold, b0, h / 2, doorZ)
  add(bx(2.32, 0.12, 0.12), mats.gold, r.door.x, h, doorZ)
}

function build() {
  const b = props.building
  if (content) disposeContent()
  content = new THREE.Group()
  scene.add(content)
  floors = []
  const bounds = b.bounds
  const cx = centre().x
  const cz = centre().z
  const W = rectW(bounds)
  const D = rectD(bounds)

  const ground = new THREE.Mesh(new THREE.PlaneGeometry(500, 500), M('#f6efdb', { roughness: 0.95 }))
  ground.rotation.x = -Math.PI / 2
  ground.position.y = -1
  content.add(ground)
  const base = new THREE.Mesh(bx(W + 8, 0.6, D + 8), M('#ddd5c0'))
  base.position.set(cx, -0.65, cz)
  content.add(base)
  const H = (b.floors.length - 1) * FH + 3.2
  for (const sx of [-1, 1])
    for (const sz of [-1, 1]) {
      const p = new THREE.Mesh(bx(0.5, H, 0.5), M('#b5ab94', { metalness: 0.5, roughness: 0.4 }))
      p.position.set(cx + (sx * (W - 0.6)) / 2, H / 2 - 0.3, cz + (sz * (D - 0.6)) / 2)
      content.add(p)
    }

  b.floors.forEach((f, i) => {
    const g = new THREE.Group()
    g.position.y = i * FH
    content.add(g)

    const slab = new THREE.Mesh(bx(W, 0.3, D), mats.slab)
    slab.position.set(cx, -0.15, cz)
    g.add(slab)
    const edges = new THREE.LineSegments(
      new THREE.EdgesGeometry(bx(W, 0.3, D)),
      new THREE.LineBasicMaterial({ color: '#b89b65', transparent: true, opacity: 0.7 })
    )
    edges.position.set(cx, -0.15, cz)
    g.add(edges)
    const fl = label(f.name, 5, '#96793f')
    fl.position.set(bounds.x0 - 3.5, 1.6, cz)
    g.add(fl)
    if (i === 0) {
      const ex = cx
      for (const s of [-1.6, 1.6]) {
        const p = new THREE.Mesh(bx(0.15, 3, 0.15), mats.gold)
        p.position.set(ex + s, 1.5, bounds.z1)
        g.add(p)
      }
      const lintel = new THREE.Mesh(bx(3.35, 0.15, 0.15), mats.gold)
      lintel.position.set(ex, 3, bounds.z1)
      g.add(lintel)
      const en = label('入口', 6, '#a8843f')
      en.position.set(ex, 4, bounds.z1 + 1.6)
      g.add(en)
    }

    const topM: THREE.Matrix4[] = []
    const legM: THREE.Matrix4[] = []
    const cylM: THREE.Matrix4[] = []
    const poleM: THREE.Matrix4[] = []
    const stripM: THREE.Matrix4[] = []
    for (const r of f.rooms) {
      const rug = new THREE.Mesh(new THREE.PlaneGeometry(rectW(r.rect) - 0.6, rectD(r.rect) - 0.6).rotateX(-Math.PI / 2), M(r.rug, { roughness: 0.95 }))
      rug.position.set(r.cx, 0.03, r.cz)
      g.add(rug)
      wallsFor(r, g)
      const rl = label(r.enabled ? r.room : `${r.room} 未开放`, 6, r.accent)
      rl.position.set(r.cx, 3.4, r.cz)
      g.add(rl)
      if (r.board) {
        const bd = r.board
        const m = new THREE.Mesh(bx(bd.vertical ? 0.08 : bd.w, 1.2, bd.vertical ? bd.w : 0.08), mats.board)
        m.position.set(bd.x, 1.55, bd.z)
        g.add(m)
      }
      for (const d of r.desks) {
        if (d.shape === 'round') {
          cylM.push(mx(d.x, 0.76, d.z, 0, d.r, 0.08, d.r))
          poleM.push(mx(d.x, 0.37, d.z, 0, 0.08, 0.74, 0.08))
        } else {
          const ry = -d.angle
          topM.push(mx(d.x, 0.76, d.z, ry, d.w, 0.08, d.d))
          const ca = Math.cos(d.angle)
          const sa = Math.sin(d.angle)
          for (const sx of [-1, 1])
            for (const sz of [-1, 1]) {
              const lx = sx * (d.w / 2 - 0.12)
              const lz = sz * (d.d / 2 - 0.12)
              legM.push(mx(d.x + lx * ca - lz * sa, 0.37, d.z + lx * sa + lz * ca, ry, 0.08, 0.74, 0.08))
            }
          if (d.power) stripM.push(mx(d.x, 0.82, d.z, ry, d.w * 0.9, 0.04, 0.1))
        }
      }
    }
    if (topM.length) g.add(instanced(geo.unit, mats.wood, topM))
    if (legM.length) g.add(instanced(geo.unit, mats.leg, legM))
    if (cylM.length) g.add(instanced(geo.cyl, mats.wood, cylM))
    if (poleM.length) g.add(instanced(geo.cyl, mats.leg, poleM))
    if (stripM.length) g.add(instanced(geo.unit, mats.power, stripM))

    // 座位：整层 4 个 InstancedMesh（椅子/支架/维修标/书本）+ 选中环
    const seats = f.seats
    const n = seats.length
    const chairs = new THREE.InstancedMesh(geo.chair, new THREE.MeshStandardMaterial({ roughness: 0.5 }), n)
    const frames = new THREE.InstancedMesh(geo.frame, mats.frame, n)
    const cones = new THREE.InstancedMesh(geo.cone, mats.cone, n)
    const books = new THREE.InstancedMesh(geo.book, mats.book, n)
    const rings = new THREE.InstancedMesh(geo.ring, mats.ring, n)
    seats.forEach((s, k) => {
      dummy.position.set(s.posX, 0, s.posY)
      dummy.rotation.set(0, s.rotation, 0)
      dummy.scale.set(1, 1, 1)
      dummy.updateMatrix()
      chairs.setMatrixAt(k, dummy.matrix)
      frames.setMatrixAt(k, dummy.matrix)
    })
    chairs.instanceMatrix.needsUpdate = frames.instanceMatrix.needsUpdate = true
    g.add(chairs, frames, cones, books, rings)
    floors.push({ level: i, group: g, chairs, cones, books, rings, seats })
  })

  builtKey = b.geomKey
  applyVisuals()
  applyVisibility()
  resetCamera(true)
}

const hide = new THREE.Matrix4().makeScale(0, 0, 0)
const col = new THREE.Color()

function applyVisuals() {
  for (const f of floors) {
    f.seats.forEach((s, k) => {
      const v = props.visuals.get(s.id)
      const color = v?.dim ? '#cfd4d9' : visualColor(v, !!props.heatMode)
      f.chairs.setColorAt(k, col.set(color))
      const st = props.heatMode ? undefined : v?.state
      if (st === 'maintenance') {
        dummy.position.set(s.posX, 0.76, s.posY)
        dummy.rotation.set(0, 0, 0)
        dummy.scale.set(1, 1, 1)
        dummy.updateMatrix()
        f.cones.setMatrixAt(k, dummy.matrix)
      } else f.cones.setMatrixAt(k, hide)
      if (st === 'occupied') {
        dummy.position.set(s.posX + Math.sin(s.rotation) * 0.7, 0.82, s.posY + Math.cos(s.rotation) * 0.7)
        dummy.rotation.set(0, s.rotation, 0)
        dummy.scale.set(1, 1, 1)
        dummy.updateMatrix()
        f.books.setMatrixAt(k, dummy.matrix)
      } else f.books.setMatrixAt(k, hide)
      if (v?.state === 'selected' || v?.state === 'mine') {
        dummy.position.set(s.posX, 0.05, s.posY)
        dummy.rotation.set(0, 0, 0)
        dummy.scale.set(1, 1, 1)
        dummy.updateMatrix()
        f.rings.setMatrixAt(k, dummy.matrix)
        f.rings.setColorAt(k, col.set(v.state === 'selected' ? '#e9c46a' : '#6ea3dd'))
      } else f.rings.setMatrixAt(k, hide)
    })
    for (const m of [f.chairs, f.cones, f.books, f.rings]) {
      m.instanceMatrix.needsUpdate = true
      if (m.instanceColor) m.instanceColor.needsUpdate = true
    }
  }
}

const activeLevel = () => props.building.floors.findIndex((f) => f.name === props.floor)

function applyVisibility() {
  const cur = activeLevel()
  for (const f of floors) f.group.visible = props.viewAll || f.level <= cur
}

function focusTarget() {
  const c = centre()
  const cur = Math.max(0, activeLevel())
  const room = props.building.rooms.find((r) => r.id === props.activeRoomId)
  if (room && !props.viewAll) tgt.set(room.cx, cur * FH + 1, room.cz)
  else if (props.viewAll) tgt.set(c.x, ((props.building.floors.length - 1) * FH) / 2 + 1, c.z)
  else tgt.set(c.x, cur * FH + 1, c.z)
}

function resetCamera(hard = false) {
  const b = props.building.bounds
  const c = centre()
  const R = Math.max(rectW(b), rectD(b) * 1.3)
  const H = (props.building.floors.length - 1) * FH
  focusTarget()
  if (hard) controls.target.copy(tgt)
  camera.position.set(c.x + R * 1.05, tgt.y + R * 0.7 + H * 0.3, c.z + R * 1.55)
  controls.minDistance = 12
  controls.maxDistance = R * 4
  controls.update()
}

/* ───── 交互 ───── */
function pick(e: PointerEvent | MouseEvent): Seat | null {
  const rect = renderer.domElement.getBoundingClientRect()
  pointer.x = ((e.clientX - rect.left) / rect.width) * 2 - 1
  pointer.y = -((e.clientY - rect.top) / rect.height) * 2 + 1
  raycaster.setFromCamera(pointer, camera)
  const meshes = floors.filter((f) => f.group.visible).map((f) => f.chairs)
  const hit = raycaster.intersectObjects(meshes, false)[0]
  if (!hit || hit.instanceId == null) return null
  const fl = floors.find((f) => f.chairs === hit.object)!
  return fl.seats[hit.instanceId] ?? null
}
let down: { x: number; y: number } | null = null
let hoverRaf = 0
function onMove(e: PointerEvent) {
  if (e.buttons) return
  if (hoverRaf) return
  hoverRaf = requestAnimationFrame(() => {
    hoverRaf = 0
    const s = pick(e)
    renderer.domElement.style.cursor = s ? 'pointer' : 'grab'
    emit('seat-hover', s, e.clientX, e.clientY)
  })
}
const onDown = (e: PointerEvent) => (down = { x: e.clientX, y: e.clientY })
function onUp(e: PointerEvent) {
  if (down && Math.hypot(e.clientX - down.x, e.clientY - down.y) < 4) {
    const s = pick(e)
    if (s) emit('seat-click', s)
  }
  down = null
}

function resize() {
  if (!renderer || !host.value) return
  const r = host.value.getBoundingClientRect()
  if (!r.width || !r.height) return
  camera.aspect = r.width / r.height
  camera.updateProjectionMatrix()
  renderer.setSize(r.width, r.height)
}

function loop() {
  raf = requestAnimationFrame(loop)
  if (!props.active) return
  const d = tgt.clone().sub(controls.target).multiplyScalar(0.12)
  controls.target.add(d)
  camera.position.add(d)
  controls.update()
  renderer.render(scene, camera)
}

function dolly(f: number) {
  camera.position.sub(controls.target).multiplyScalar(f).add(controls.target)
}
defineExpose({ reset: () => resetCamera(false), dolly })

let ro: ResizeObserver | undefined
onMounted(() => {
  scene = new THREE.Scene()
  scene.background = new THREE.Color('#fffff0')
  scene.fog = new THREE.Fog('#fffff0', 110, 300)
  camera = new THREE.PerspectiveCamera(40, 1, 0.1, 600)
  renderer = new THREE.WebGLRenderer({ antialias: true })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.outputColorSpace = THREE.SRGBColorSpace
  renderer.toneMapping = THREE.ACESFilmicToneMapping
  renderer.toneMappingExposure = 1.1
  host.value!.appendChild(renderer.domElement)
  controls = new OrbitControls(camera, renderer.domElement)
  controls.enableDamping = true
  controls.dampingFactor = 0.06
  controls.maxPolarAngle = Math.PI * 0.49
  scene.add(new THREE.HemisphereLight(0xdce8ff, 0xcfc4ae, 2.3))
  const key = new THREE.DirectionalLight(0xffe2b3, 2.6)
  key.position.set(-30, 50, 30)
  scene.add(key)
  const fill = new THREE.DirectionalLight(0x9cc4f0, 1.5)
  fill.position.set(40, 20, -20)
  scene.add(fill)

  renderer.domElement.addEventListener('pointermove', onMove)
  renderer.domElement.addEventListener('pointerdown', onDown)
  renderer.domElement.addEventListener('pointerup', onUp)
  renderer.domElement.addEventListener('pointerleave', () => emit('seat-hover', null, 0, 0))
  ro = new ResizeObserver(resize)
  ro.observe(host.value!)
  build()
  resize()
  loop()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  cancelAnimationFrame(hoverRaf)
  ro?.disconnect()
  controls?.dispose()
  if (content) disposeContent()
  geo.chair.dispose()
  renderer?.dispose()
  renderer?.forceContextLoss()
  renderer?.domElement.remove()
})

watch(() => props.building.geomKey, () => builtKey !== props.building.geomKey && build())
watch(() => [props.visuals, props.heatMode], applyVisuals)
watch(() => [props.floor, props.viewAll], () => {
  applyVisibility()
  focusTarget()
})
watch(() => props.activeRoomId, focusTarget)
watch(() => props.active, (a) => a && resize())
</script>

<template>
  <div ref="host" class="scene" />
</template>

<style scoped>
.scene {
  position: absolute;
  inset: 0;
}
.scene :deep(canvas) {
  display: block;
  cursor: grab;
}
</style>
