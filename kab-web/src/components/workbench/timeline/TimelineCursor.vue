<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { TimelineController, type KeyFrame } from './TimelineCursor'

interface Props {
  currentFrame: number
  totalFrames: number
  keyFrames?: KeyFrame[]
}

interface Emits {
  (e: 'seek', frame: number): void
  (e: 'play'): void
}

const props = defineProps<Props>()
const emit = defineEmits<Emits>()

const canvasRef = ref<HTMLCanvasElement>()
const controller = new TimelineController(props.totalFrames)

onMounted(() => {
  if (canvasRef.value) {
    controller.bind(canvasRef.value)
  }
  controller.setKeyFrames(props.keyFrames ?? [])
  controller.setCurrentFrame(props.currentFrame)
})

onUnmounted(() => {
  controller.unbind()
})

watch(() => props.currentFrame, (val) => {
  controller.setCurrentFrame(val)
})

watch(() => props.totalFrames, (val) => {
  controller.setTotalFrames(val)
})

watch(() => props.keyFrames, (val) => {
  controller.setKeyFrames(val ?? [])
})

// 订阅控制器事件
controller.onFrameChange((frame) => {
  emit('seek', frame)
})

controller.onPlayStateChange((playing) => {
  if (playing) emit('play')
})
</script>

<template>
  <canvas ref="canvasRef" class="timeline-canvas" />
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.timeline-canvas {
  width: 100%;
  height: 100%;
  display: block;
  cursor: crosshair;
  touch-action: none;
}
</style>