/**
 * 时间轴光标控制器
 * 设计依据：原型 workbench.html 底部时间轴
 */

export interface KeyFrame {
  frame: number
  label?: string
  color?: string
}

export class TimelineCursor {
  private currentProgress = 0 // 0-1
  private keyFrames: KeyFrame[] = []
  private listeners: Set<(progress: number) => void> = new Set()
  private dragging = false
  private canvas: HTMLCanvasElement | null = null
  private ctx: CanvasRenderingContext2D | null = null
  private animationId: number | null = null

  /** 绑定 Canvas 元素 */
  bind(canvas: HTMLCanvasElement): void {
    this.canvas = canvas
    this.ctx = canvas.getContext('2d')
    this.setupEvents()
    this.render()
  }

  /** 解绑 */
  unbind(): void {
    if (this.canvas) {
      this.canvas.removeEventListener('mousedown', this.onMouseDown)
      this.canvas.removeEventListener('mousemove', this.onMouseMove)
      this.canvas.removeEventListener('mouseup', this.onMouseUp)
      this.canvas.removeEventListener('mouseleave', this.onMouseLeave)
      window.removeEventListener('mousemove', this.onWindowMouseMove)
      window.removeEventListener('mouseup', this.onWindowMouseUp)
    }
    if (this.animationId) cancelAnimationFrame(this.animationId)
  }

  /** 设置关键帧 */
  setKeyFrames(frames: KeyFrame[]): void {
    this.keyFrames = frames
    this.render()
  }

  /** 跳转到指定进度 */
  seek(progress: number): void {
    this.currentProgress = Math.max(0, Math.min(1, progress))
    this.render()
    this.notify()
  }

  /** 获取当前进度 */
  getProgress(): number {
    return this.currentProgress
  }

  /** 订阅进度变化 */
  subscribe(listener: (progress: number) => void): () => void {
    this.listeners.add(listener)
    return () => this.listeners.delete(listener)
  }

  private setupEvents(): void {
    if (!this.canvas) return

    this.canvas.addEventListener('mousedown', this.onMouseDown)
    this.canvas.addEventListener('mousemove', this.onMouseMove)
    this.canvas.addEventListener('mouseup', this.onMouseUp)
    this.canvas.addEventListener('mouseleave', this.onMouseLeave)
    window.addEventListener('mousemove', this.onWindowMouseMove)
    window.addEventListener('mouseup', this.onWindowMouseUp)
  }

  private onMouseDown = (e: MouseEvent): void => {
    if (!this.canvas) return
    this.dragging = true
    this.seekFromEvent(e)
  }

  private onMouseMove = (e: MouseEvent): void => {
    if (this.dragging) this.seekFromEvent(e)
  }

  private onMouseUp = (): void => {
    this.dragging = false
  }

  private onMouseLeave = (): void => {
    this.dragging = false
  }

  private onWindowMouseMove = (e: MouseEvent): void => {
    if (this.dragging) this.seekFromEvent(e)
  }

  private onWindowMouseUp = (): void => {
    this.dragging = false
  }

  private seekFromEvent(e: MouseEvent): void {
    if (!this.canvas) return
    const rect = this.canvas.getBoundingClientRect()
    const x = e.clientX - rect.left
    const progress = x / rect.width
    this.seek(progress)
  }

  private render(): void {
    if (!this.canvas || !this.ctx) return

    const { width, height } = this.canvas
    const ctx = this.ctx

    // 高 DPI 支持
    const dpr = window.devicePixelRatio || 1
    if (this.canvas.width !== width * dpr || this.canvas.height !== height * dpr) {
      this.canvas.width = width * dpr
      this.canvas.height = height * dpr
      this.canvas.style.width = width + 'px'
      this.canvas.style.height = height + 'px'
      ctx.scale(dpr, dpr)
    }

    ctx.clearRect(0, 0, width, height)

    // 背景轨道
    const trackY = height / 2
    const trackHeight = 6
    const padding = 12

    ctx.fillStyle = '#334155' // Slate-700
    ctx.fillRect(padding, trackY - trackHeight / 2, width - padding * 2, trackHeight)

    // 进度填充
    const progressX = padding + (width - padding * 2) * this.currentProgress
    ctx.fillStyle = '#4f46e5' // Primary
    ctx.fillRect(padding, trackY - trackHeight / 2, progressX - padding, trackHeight)

    // 关键帧标记
    this.keyFrames.forEach((kf) => {
      const x = padding + (width - padding * 2) * (kf.frame / 100) // 假设 100 帧为基准
      ctx.fillStyle = kf.color || '#10b981' // Emerald-500
      ctx.beginPath()
      ctx.arc(x, trackY, 5, 0, Math.PI * 2)
      ctx.fill()

      // 标签
      if (kf.label) {
        ctx.fillStyle = '#94a3b8' // Slate-400
        ctx.font = '10px sans-serif'
        ctx.textAlign = 'center'
        ctx.fillText(kf.label, x, trackY - 12)
      }
    })

    // 当前帧指示器
    ctx.fillStyle = '#f8fafc' // Slate-50
    ctx.beginPath()
    ctx.moveTo(progressX, trackY - 14)
    ctx.lineTo(progressX - 6, trackY - 2)
    ctx.lineTo(progressX + 6, trackY - 2)
    ctx.closePath()
    ctx.fill()

    // 垂直线
    ctx.strokeStyle = '#4f46e5'
    ctx.setLineDash([4, 4])
    ctx.beginPath()
    ctx.moveTo(progressX, 0)
    ctx.lineTo(progressX, height)
    ctx.stroke()
    ctx.setLineDash([])

    // 当前帧号显示
    ctx.fillStyle = '#cbd5e1' // Slate-300
    ctx.font = '12px monospace'
    ctx.textAlign = 'center'
    const frameNum = Math.round(this.currentProgress * 100) // 简化
    ctx.fillText(`${frameNum}`, progressX, height - 4)
  }

  private notify(): void {
    this.listeners.forEach((l) => l(this.currentProgress))
  }
}

/**
 * 时间轴 Vue 组件的辅助类
 */
export class TimelineController {
  private cursor: TimelineCursor
  private totalFrames: number
  private currentFrame: number
  private playing = false
  private playbackSpeed = 1
  private playTimer: number | null = null
  private frameChangeListeners: Set<(frame: number) => void> = new Set()
  private playStateListeners: Set<(playing: boolean) => void> = new Set()

  constructor(totalFrames: number = 100) {
    this.cursor = new TimelineCursor()
    this.totalFrames = totalFrames
    this.currentFrame = 0
    this.cursor.subscribe((progress) => {
      this.currentFrame = Math.round(progress * (this.totalFrames - 1))
      this.notifyFrameChange()
    })
  }

  bind(canvas: HTMLCanvasElement): void {
    this.cursor.bind(canvas)
  }

  unbind(): void {
    this.cursor.unbind()
    this.stopPlay()
  }

  setTotalFrames(frames: number): void {
    this.totalFrames = frames
  }

  getCurrentFrame(): number {
    return this.currentFrame
  }

  setCurrentFrame(frame: number): void {
    this.currentFrame = Math.max(0, Math.min(frame, this.totalFrames - 1))
    this.cursor.seek(this.currentFrame / (this.totalFrames - 1))
  }

  nextFrame(): void {
    this.setCurrentFrame(this.currentFrame + 1)
  }

  prevFrame(): void {
    this.setCurrentFrame(this.currentFrame - 1)
  }

  togglePlay(): void {
    this.playing ? this.stopPlay() : this.startPlay()
  }

  private startPlay(): void {
    this.playing = true
    this.notifyPlayState()
    this.playLoop()
  }

  private stopPlay(): void {
    this.playing = false
    this.notifyPlayState()
    if (this.playTimer) clearTimeout(this.playTimer)
  }

  private playLoop(): void {
    if (!this.playing) return
    this.nextFrame()
    const delay = 1000 / (30 * this.playbackSpeed)
    this.playTimer = window.setTimeout(() => this.playLoop(), delay)
  }

  setPlaybackSpeed(speed: number): void {
    this.playbackSpeed = speed
  }

  setKeyFrames(frames: KeyFrame[]): void {
    this.cursor.setKeyFrames(frames)
  }

  onFrameChange(listener: (frame: number) => void): () => void {
    this.frameChangeListeners.add(listener)
    return () => this.frameChangeListeners.delete(listener)
  }

  onPlayStateChange(listener: (playing: boolean) => void): () => void {
    this.playStateListeners.add(listener)
    return () => this.playStateListeners.delete(listener)
  }

  private notifyFrameChange(): void {
    this.frameChangeListeners.forEach((l) => l(this.currentFrame))
  }

  private notifyPlayState(): void {
    this.playStateListeners.forEach((l) => l(this.playing))
  }
}