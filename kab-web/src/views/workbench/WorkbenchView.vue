<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as THREE from 'three'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight, Box, Crop, Aim, ScaleToOriginal, Check, Promotion,
  DArrowLeft, DArrowRight, VideoPlay, VideoPause,
  Setting, Histogram, Lock,
} from '@element-plus/icons-vue'
import { useSelectionStore } from '@/stores/selection'
import { CommandStack } from '@/components/workbench/command/CommandStack'
import TimelineCursor from '@/components/workbench/timeline/TimelineCursor.vue'
import type { KeyFrame } from '@/components/workbench/timeline/TimelineCursor'
import { SceneBridge, type FrameData, type Cuboid3D } from '@/components/workbench/three/SceneBridge'
import { GeometryEngine } from '@/components/workbench/canvas2d/geometry'
import { RangeReader } from '@/components/workbench/pointcloud/RangeReader'
import { CopcLoader } from '@/components/workbench/pointcloud/CopcLoader'

const route = useRoute()
const router = useRouter()
const selectionStore = useSelectionStore()

const taskId = computed(() => (route.params.taskId ? Number(route.params.taskId) : null))

const sidebarTab = ref<'objects' | 'properties' | 'layers'>('objects')
const timelineVisible = ref(true)
const propertiesVisible = ref(true)

const currentFrame = ref(0)
const totalFrames = ref(100)
const playing = ref(false)
const playbackSpeed = ref(1)

const toolbarTools = ref<'select' | 'box' | 'polygon' | 'point' | 'measure'>('select')

interface ObjectGeometry {
  center: [number, number, number]
  dimensions: [number, number, number]
  rotation: [number, number, number]
}

interface AnnotationObject {
  id: string
  type: 'cuboid' | 'polygon' | 'polyline' | 'point' | 'keypoint'
  label: string
  attributes: Record<string, unknown>
  geometry: ObjectGeometry | null
  selected: boolean
  visible: boolean
  locked: boolean
}

const frames = ref<Array<{ index: number; timestamp: number; objects: AnnotationObject[] }>>([])
const currentObjects = computed(() => frames.value[currentFrame.value]?.objects ?? [])

const commandStack = new CommandStack()
let sceneBridge: SceneBridge | null = null
let geometryEngine: GeometryEngine | null = null
let rangeReader: RangeReader | null = null
let copcLoader: CopcLoader | null = null

let animationFrameId: number | null = null
let playTimer: number | null = null

// ---------- 对象树 ----------

interface TreeNodeData {
  id: string
  label: string
  type: string
  visible: boolean
  locked: boolean
  selected: boolean
  children?: TreeNodeData[]
}

const treeData = computed<TreeNodeData[]>(() => [
  {
    id: 'frame',
    label: `当前帧 #${currentFrame.value}`,
    type: 'frame',
    visible: true,
    locked: false,
    selected: false,
    children: currentObjects.value.map((obj) => ({
      id: obj.id,
      label: obj.label,
      type: obj.type,
      visible: obj.visible,
      locked: obj.locked,
      selected: obj.selected,
    })),
  },
])

const treeProps = { children: 'children', label: 'label' }
const visibleLayers = ref(['pointcloud', 'cuboid', 'bbox2d', 'segmentation', 'keypoints'])
const keyFrames = ref<KeyFrame[]>([
  { frame: 0, label: '起始' },
  { frame: 25 },
  { frame: 50 },
  { frame: 75 },
  { frame: 99 },
])

// ---------- 选中对象属性（可编辑） ----------

const selectedLabel = computed({
  get: () => {
    const data = selectionStore.selectedArray[0]?.data as Record<string, unknown> | undefined
    return data ? String(data.label ?? '') : ''
  },
  set: (value: string) => {
    const data = selectionStore.selectedArray[0]?.data as Record<string, unknown> | undefined
    if (data) data.label = value
  },
})

const selectedAttributes = computed({
  get: () => {
    const data = selectionStore.selectedArray[0]?.data as Record<string, unknown> | undefined
    const attrs = data?.attributes
    return attrs ? JSON.stringify(attrs) : ''
  },
  set: (value: string) => {
    const data = selectionStore.selectedArray[0]?.data as Record<string, unknown> | undefined
    if (!data) return
    try {
      data.attributes = JSON.parse(value)
    } catch {
      ElMessage.error('属性必须是合法 JSON')
    }
  },
})

// ---------- 初始化 ----------

async function initWorkbench() {
  if (!taskId.value) return

  // 初始化 Three.js 场景
  const canvas3d = document.getElementById('canvas-3d') as HTMLCanvasElement | null
  if (canvas3d) {
    sceneBridge = new SceneBridge({ canvas: canvas3d })
    await sceneBridge.init()
    sceneBridge.setOnObjectSelect(handleObjectSelect)
  }

  // 初始化 Canvas2D 几何引擎
  const canvas2d = document.getElementById('canvas-2d') as HTMLCanvasElement | null
  if (canvas2d) {
    geometryEngine = new GeometryEngine(canvas2d)
    geometryEngine.init()
    geometryEngine.setOnSelectionChange((ids) => {
      selectionStore.replaceSelection(
        ids.map((id) => {
          const obj = currentObjects.value.find((o) => o.id === id)
          return { id, type: obj?.type ?? 'object', data: obj as unknown as Record<string, unknown> | undefined }
        })
      )
    })
  }

  // 初始化点云加载器
  rangeReader = new RangeReader()
  await rangeReader.init()
  copcLoader = new CopcLoader(rangeReader)

  // 加载模拟数据
  await loadMockData()
  applyCurrentFrame()

  // 启动渲染循环
  startRenderLoop()
}

async function loadMockData() {
  frames.value = Array.from({ length: 100 }, (_, i) => ({
    index: i,
    timestamp: i * 100,
    objects: [
      {
        id: `obj-${i}-1`,
        type: 'cuboid',
        label: 'Car',
        attributes: { occlusion: 'none' },
        geometry: { center: [8, 0, 12], dimensions: [4.2, 1.6, 1.8], rotation: [0, 0, 0] },
        selected: false,
        visible: true,
        locked: false,
      },
      {
        id: `obj-${i}-2`,
        type: 'cuboid',
        label: 'Pedestrian',
        attributes: {},
        geometry: { center: [-3, 0, 18], dimensions: [0.7, 1.8, 0.7], rotation: [0, 0, 0] },
        selected: false,
        visible: true,
        locked: false,
      },
    ],
  }))
  totalFrames.value = frames.value.length
}

function buildFrameData(): FrameData {
  const frame = frames.value[currentFrame.value]
  const cuboids: Cuboid3D[] = (frame?.objects ?? [])
    .filter((obj) => obj.type === 'cuboid' && obj.geometry)
    .map((obj) => ({
      id: obj.id,
      center: new THREE.Vector3(...obj.geometry!.center),
      dimensions: new THREE.Vector3(...obj.geometry!.dimensions),
      rotation: new THREE.Euler(...obj.geometry!.rotation),
      label: obj.label,
      selected: obj.selected,
    }))

  return {
    frameIndex: currentFrame.value,
    timestamp: frame?.timestamp ?? 0,
    cuboids,
  }
}

function applyCurrentFrame() {
  if (sceneBridge) sceneBridge.loadFrame(buildFrameData())
  if (geometryEngine) geometryEngine.setFrame(currentFrame.value)
}

function startRenderLoop() {
  const render = () => {
    if (sceneBridge) sceneBridge.render()
    if (geometryEngine) geometryEngine.render()
    animationFrameId = requestAnimationFrame(render)
  }
  render()
}

function stopRenderLoop() {
  if (animationFrameId) cancelAnimationFrame(animationFrameId)
  animationFrameId = null
}

// ---------- 帧导航 ----------

function gotoFrame(index: number) {
  const clamped = Math.max(0, Math.min(index, totalFrames.value - 1))
  if (clamped !== currentFrame.value) {
    currentFrame.value = clamped
    applyCurrentFrame()
  }
}

function nextFrame() { gotoFrame(currentFrame.value + 1) }
function prevFrame() { gotoFrame(currentFrame.value - 1) }

function togglePlay() {
  playing.value = !playing.value
  if (playing.value) playLoop()
  else if (playTimer) { clearTimeout(playTimer); playTimer = null }
}

function playLoop() {
  if (!playing.value) return
  nextFrame()
  const delay = 1000 / (30 * playbackSpeed.value)
  playTimer = window.setTimeout(() => playLoop(), delay)
}

function setTool(tool: typeof toolbarTools.value) {
  toolbarTools.value = tool
  if (geometryEngine) geometryEngine.setTool(tool)
}

// ---------- 选择与快捷键 ----------

function handleObjectSelect(objectId: string | null, multi = false) {
  if (!objectId) {
    selectionStore.clear()
    return
  }
  if (multi) {
    selectionStore.toggle(objectId)
  } else {
    selectionStore.replaceSelection(
      currentObjects.value
        .filter((o) => o.id === objectId)
        .map((o) => ({ id: o.id, type: o.type, data: o as unknown as Record<string, unknown> }))
    )
  }
}

function handleKeyDown(event: KeyboardEvent) {
  if (event.target instanceof HTMLInputElement || event.target instanceof HTMLTextAreaElement) return

  switch (event.code) {
    case 'Space':
      event.preventDefault()
      togglePlay()
      break
    case 'ArrowRight':
      event.preventDefault()
      nextFrame()
      break
    case 'ArrowLeft':
      event.preventDefault()
      prevFrame()
      break
    case 'KeyV':
      setTool('select')
      break
    case 'KeyB':
      setTool('box')
      break
    case 'KeyP':
      setTool('polygon')
      break
    case 'KeyZ':
      if (event.ctrlKey || event.metaKey) {
        event.preventDefault()
        if (event.shiftKey) commandStack.redo()
        else commandStack.undo()
      }
      break
    case 'KeyS':
      if (event.ctrlKey || event.metaKey) {
        event.preventDefault()
        handleSave()
      }
      break
    case 'Delete':
    case 'Backspace':
      if (selectionStore.hasSelection) handleDeleteSelected()
      break
  }
}

// ---------- 标注操作 ----------

function handleSave() {
  // TODO: 调用保存 API
  ElMessage.success('标注已保存（草稿）')
}

function handleSubmit() {
  ElMessageBox.confirm('确定要提交标注任务吗？提交后将进入审核流程。', '提交确认', {
    confirmButtonText: '提交', cancelButtonText: '取消', type: 'warning',
  }).then(() => { ElMessage.success('提交成功'); router.push('/tasks') }).catch(() => {})
}

function handleDeleteSelected() {
  const ids = selectionStore.selectedIdArray.map(String)
  if (ids.length === 0) return
  const frame = frames.value[currentFrame.value]
  if (!frame) return

  const removed = frame.objects.filter((o) => ids.includes(o.id))
  commandStack.execute({
    description: '删除标注对象',
    execute: () => {
      frame.objects = frame.objects.filter((o) => !ids.includes(o.id))
    },
    undo: () => {
      frame.objects = [...frame.objects, ...removed]
    },
  })
  selectionStore.clear()
  applyCurrentFrame()
}

// ---------- 生命周期 ----------

onMounted(() => {
  initWorkbench()
  window.addEventListener('keydown', handleKeyDown)
})

onUnmounted(() => {
  stopRenderLoop()
  if (playTimer) clearTimeout(playTimer)
  sceneBridge?.dispose()
  geometryEngine?.dispose()
  rangeReader?.dispose()
  copcLoader?.dispose()
  window.removeEventListener('keydown', handleKeyDown)
})

watch(taskId, () => {
  if (taskId.value) initWorkbench()
})
</script>

<template>
  <div class="workbench-container">
    <!-- 顶部工具栏 -->
    <div class="workbench-header">
      <div class="workbench-toolbar">
        <el-button-group>
          <el-button :class="{ active: toolbarTools === 'select' }" @click="setTool('select')" title="选择 (V)"><el-icon><ArrowRight /></el-icon></el-button>
          <el-button :class="{ active: toolbarTools === 'box' }" @click="setTool('box')" title="3D框 (B)"><el-icon><Box /></el-icon></el-button>
          <el-button :class="{ active: toolbarTools === 'polygon' }" @click="setTool('polygon')" title="多边形 (P)"><el-icon><Crop /></el-icon></el-button>
          <el-button :class="{ active: toolbarTools === 'point' }" @click="setTool('point')" title="关键点"><el-icon><Aim /></el-icon></el-button>
          <el-button :class="{ active: toolbarTools === 'measure' }" @click="setTool('measure')" title="测量"><el-icon><ScaleToOriginal /></el-icon></el-button>
        </el-button-group>
        <el-divider direction="vertical" />
        <el-button @click="handleSave" title="保存 (Ctrl+S)"><el-icon><Check /></el-icon> 保存</el-button>
        <el-button type="primary" @click="handleSubmit"><el-icon><Promotion /></el-icon> 提交</el-button>
      </div>
      <div class="workbench-title">
        <span>任务 #{{ taskId || '新建' }}</span>
        <el-tag v-if="taskId" size="small">进行中</el-tag>
      </div>
    </div>

    <!-- 画布区域 -->
    <div class="workbench-canvas-area">
      <canvas id="canvas-3d" class="workbench-canvas"></canvas>
      <canvas id="canvas-2d" class="workbench-canvas" style="pointer-events: none;"></canvas>

      <!-- 右侧属性/图层面板 -->
      <div class="workbench-sidebar" v-show="propertiesVisible">
        <el-tabs v-model="sidebarTab" type="card">
          <el-tab-pane label="对象列表" name="objects">
            <el-scrollbar>
              <el-tree
                :data="treeData"
                :props="treeProps"
                show-checkbox
                node-key="id"
                default-expand-all
                :highlight-current="true"
              >
                <template #default="{ data }">
                  <div class="tree-node">
                    <el-checkbox :model-value="data.visible" @change="(val: unknown) => (data.visible = Boolean(val))" size="small" />
                    <span :class="{ locked: data.locked, selected: data.selected }">
                      {{ data.label }} ({{ data.type }})
                    </span>
                    <el-button v-if="data.locked !== undefined" size="small" circle @click.stop="data.locked = !data.locked" :type="data.locked ? 'primary' : ''"><el-icon><Lock /></el-icon></el-button>
                  </div>
                </template>
              </el-tree>
            </el-scrollbar>
          </el-tab-pane>
          <el-tab-pane label="属性" name="properties">
            <div v-if="selectionStore.count > 0" class="properties-panel">
              <el-descriptions border :column="1" size="small">
                <el-descriptions-item label="对象数量">{{ selectionStore.count }}</el-descriptions-item>
                <el-descriptions-item label="类型" v-for="item in selectionStore.selectedArray" :key="item.id">{{ item.type }}</el-descriptions-item>
              </el-descriptions>
              <el-divider />
              <el-form :model="selectionStore.selectedArray[0]?.data ?? {}" label-width="80px" size="small">
                <el-form-item label="标签"><el-input v-model="selectedLabel" /></el-form-item>
                <el-form-item label="属性"><el-input v-model="selectedAttributes" /></el-form-item>
              </el-form>
            </div>
            <div v-else class="empty-state">未选中对象</div>
          </el-tab-pane>
          <el-tab-pane label="图层" name="layers">
            <el-checkbox-group v-model="visibleLayers">
              <el-checkbox value="pointcloud">点云</el-checkbox>
              <el-checkbox value="cuboid">3D框</el-checkbox>
              <el-checkbox value="bbox2d">2D框</el-checkbox>
              <el-checkbox value="segmentation">分割</el-checkbox>
              <el-checkbox value="keypoints">关键点</el-checkbox>
            </el-checkbox-group>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <!-- 底部时间轴 -->
    <div class="workbench-timeline" v-show="timelineVisible">
      <TimelineCursor
        :current-frame="currentFrame"
        :total-frames="totalFrames"
        :key-frames="keyFrames"
        @seek="gotoFrame"
        @play="togglePlay"
      />
    </div>

    <!-- 状态栏 -->
    <div class="workbench-status-bar">
      <div class="status-left">
        <span>帧: {{ currentFrame + 1 }} / {{ totalFrames }}</span>
        <el-divider direction="vertical" />
        <span>对象: {{ currentObjects.length }}</span>
        <el-divider direction="vertical" />
        <span>选中: {{ selectionStore.count }}</span>
      </div>
      <div class="status-center">
        <el-button-group>
          <el-button @click="prevFrame" title="上一帧 (←)"><el-icon><DArrowLeft /></el-icon></el-button>
          <el-button @click="togglePlay" :loading="playing"><el-icon v-if="!playing"><VideoPlay /></el-icon><el-icon v-else><VideoPause /></el-icon></el-button>
          <el-button @click="nextFrame" title="下一帧 (→)"><el-icon><DArrowRight /></el-icon></el-button>
        </el-button-group>
        <el-select v-model="playbackSpeed" style="width: 80px; margin-left: 8px" placeholder="1x">
          <el-option label="0.5x" :value="0.5" /><el-option label="1x" :value="1" /><el-option label="2x" :value="2" />
        </el-select>
      </div>
      <div class="status-right">
        <el-button @click="propertiesVisible = !propertiesVisible" :type="propertiesVisible ? 'primary' : ''" title="属性面板"><el-icon><Setting /></el-icon></el-button>
        <el-button @click="timelineVisible = !timelineVisible" :type="timelineVisible ? 'primary' : ''" title="时间轴"><el-icon><Histogram /></el-icon></el-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.workbench-container { height: 100%; display: flex; flex-direction: column; background: $kab-bg-primary; }

.workbench-header {
  display: flex; align-items: center; justify-content: space-between;
  padding: $kab-space-md $kab-space-lg; background: $kab-bg-secondary;
  border-bottom: 1px solid $kab-border-color; flex-shrink: 0;
}

.workbench-toolbar { display: flex; align-items: center; gap: $kab-space-sm; flex-wrap: wrap; }
.workbench-toolbar :deep(.el-button) { padding: 0 $kab-space-sm; }
.workbench-toolbar :deep(.el-button--primary) { background: linear-gradient(135deg, $kab-primary, $kab-primary-dark) !important; border: none !important; }
.workbench-toolbar :deep(.el-divider) { margin: 0 $kab-space-sm; height: 24px; }

.workbench-title { display: flex; align-items: center; gap: $kab-space-sm; font-weight: 500; color: $kab-text-primary; }

.workbench-canvas-area { flex: 1; position: relative; overflow: hidden; display: flex; }
.workbench-canvas { width: 100%; height: 100%; display: block; position: absolute; top: 0; left: 0; }
#canvas-3d { z-index: 1; }
#canvas-2d { z-index: 2; pointer-events: none; }

.workbench-sidebar { width: 320px; min-width: 280px; background: $kab-bg-secondary; border-left: 1px solid $kab-border-color; display: flex; flex-direction: column; overflow: hidden; z-index: 10; }
.workbench-sidebar :deep(.el-tabs__nav) { border-bottom: 1px solid $kab-border-color; }
.workbench-sidebar :deep(.el-tab-pane) { height: 100%; overflow: auto; padding: $kab-space-md; }
.workbench-sidebar :deep(.el-tree) { background: transparent; }
.tree-node { display: flex; align-items: center; gap: $kab-space-xs; width: 100%; }
.tree-node .locked { color: $kab-primary; font-weight: 500; }
.tree-node .selected { color: $kab-primary; }

.properties-panel { padding: $kab-space-sm 0; }
.empty-state { display: flex; align-items: center; justify-content: center; height: 100%; color: $kab-text-muted; font-size: 13px; }

.workbench-timeline { height: 200px; background: $kab-bg-primary; border-top: 1px solid $kab-border-color; position: relative; }

.workbench-status-bar {
  display: flex; align-items: center; justify-content: space-between;
  padding: $kab-space-xs $kab-space-md; background: $kab-bg-tertiary;
  border-top: 1px solid $kab-border-color; font-size: 12px; color: $kab-text-muted; flex-shrink: 0;
}
.status-left, .status-center, .status-right { display: flex; align-items: center; gap: $kab-space-sm; }
.status-center :deep(.el-select) { width: 80px; }
.status-center :deep(.el-button-group) { margin-right: $kab-space-sm; }
</style>
