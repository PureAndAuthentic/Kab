/**
 * Canvas2D 几何引擎
 * 设计依据：原型 workbench.html - 2D 画布交互（矩形框、多边形、关键点、测量）
 * 负责：2D 绘制、鼠标交互、几何计算、坐标变换
 */

export type ToolType = 'select' | 'box' | 'polygon' | 'polyline' | 'point' | 'keypoint' | 'measure'

export interface Point2D {
  x: number
  y: number
}

export interface BBox2D {
  type: 'bbox'
  x: number
  y: number
  width: number
  height: number
  label: string
  id: string
  color?: string
  selected?: boolean
}

export interface Polygon2D {
  type: 'polygon' | 'polyline'
  points: Point2D[]
  label: string
  id: string
  color?: string
  selected?: boolean
  closed?: boolean
}

export interface Keypoint2D {
  type: 'keypoint'
  points: Array<Point2D & { name: string; visible: boolean }>
  label: string
  id: string
  color?: string
  selected?: boolean
}

export interface PointAnnotation {
  type: 'point'
  x: number
  y: number
  label: string
  id: string
  color?: string
  selected?: boolean
}

export interface MeasureResult {
  type: 'distance' | 'angle' | 'area'
  points: Point2D[]
  value: number
  unit: string
}

export type Annotation2D = BBox2D | Polygon2D | Keypoint2D | PointAnnotation

export interface ViewportTransform {
  scale: number
  offsetX: number
  offsetY: number
}

export class GeometryEngine {
  private canvas: HTMLCanvasElement
  private ctx: CanvasRenderingContext2D
  private transform: ViewportTransform = { scale: 1, offsetX: 0, offsetY: 0 }

  // 当前工具状态
  private currentTool: ToolType = 'select'
  private drawing = false
  private currentAnnotation: Partial<Annotation2D> | null = null
  private tempPoints: Point2D[] = []

  // 数据
  private annotations: Map<string, Annotation2D> = new Map()
  private selectedIds: Set<string> = new Set()
  private hoveredId: string | null = null

  // 回调
  private onSelectionChange?: (ids: string[]) => void
  private onAnnotationCreate?: (annotation: Annotation2D) => void
  private onAnnotationUpdate?: (annotation: Annotation2D) => void

  // 交互状态
  private dragStart: Point2D | null = null
  private dragTarget: { annotation: Annotation2D; handle?: string } | null = null
  private lastMouse: Point2D = { x: 0, y: 0 }

  // 常量
  private readonly HANDLE_SIZE = 8
  private readonly MIN_BOX_SIZE = 10

  constructor(canvas: HTMLCanvasElement) {
    this.canvas = canvas
    const ctx = canvas.getContext('2d')
    if (!ctx) throw new Error('Canvas 2D context not supported')
    this.ctx = ctx

    this.setupCanvas()
    this.bindEvents()
  }

  private setupCanvas(): void {
    this.resize()
    this.canvas.style.touchAction = 'none'
  }

  private bindEvents(): void {
    this.canvas.addEventListener('mousedown', this.onMouseDown)
    this.canvas.addEventListener('mousemove', this.onMouseMove)
    this.canvas.addEventListener('mouseup', this.onMouseUp)
    this.canvas.addEventListener('dblclick', this.onDoubleClick)
    this.canvas.addEventListener('wheel', this.onWheel, { passive: false })
    this.canvas.addEventListener('contextmenu', (e) => e.preventDefault())
    window.addEventListener('resize', this.onResize)
  }

  private onResize = (): void => {
    this.resize()
  }

  private resize(): void {
    const dpr = window.devicePixelRatio || 1
    const rect = this.canvas.getBoundingClientRect()
    this.canvas.width = rect.width * dpr
    this.canvas.height = rect.height * dpr
    this.ctx.scale(dpr, dpr)
    this.canvas.style.width = rect.width + 'px'
    this.canvas.style.height = rect.height + 'px'
  }

  /** 初始化 */
  init(): void {
    this.render()
  }

  /** 设置当前工具 */
  setTool(tool: ToolType): void {
    this.currentTool = tool
    this.cancelDrawing()
    this.updateCursor()
  }

  /** 获取当前工具 */
  getTool(): ToolType {
    return this.currentTool
  }

  /** 设置帧索引（用于多帧数据切换） */
  setFrame(_frameIndex: number): void {
    // 实际项目中会加载对应帧的标注数据
  }

  /** 加载标注数据 */
  loadAnnotations(annotations: Annotation2D[]): void {
    this.annotations.clear()
    annotations.forEach((ann) => this.annotations.set(ann.id, ann))
    this.render()
  }

  /** 获取所有标注 */
  getAnnotations(): Annotation2D[] {
    return Array.from(this.annotations.values())
  }

  /** 获取选中标注 */
  getSelected(): Annotation2D[] {
    return Array.from(this.selectedIds).map((id) => this.annotations.get(id)!).filter(Boolean)
  }

  /** 设置选中 */
  setSelection(ids: string[], multi = false): void {
    if (!multi) this.selectedIds.clear()
    ids.forEach((id) => {
      if (this.annotations.has(id)) this.selectedIds.add(id)
    })
    this.render()
    this.onSelectionChange?.(Array.from(this.selectedIds))
  }

  /** 设置变换 */
  setTransform(transform: Partial<ViewportTransform>): void {
    this.transform = { ...this.transform, ...transform }
    this.render()
  }

  /** 获取变换 */
  getTransform(): ViewportTransform {
    return { ...this.transform }
  }

  /** 屏幕坐标转画布坐标 */
  screenToCanvas(clientX: number, clientY: number): Point2D {
    const rect = this.canvas.getBoundingClientRect()
    return {
      x: (clientX - rect.left - this.transform.offsetX) / this.transform.scale,
      y: (clientY - rect.top - this.transform.offsetY) / this.transform.scale,
    }
  }

  /** 画布坐标转屏幕坐标 */
  canvasToScreen(x: number, y: number): Point2D {
    const rect = this.canvas.getBoundingClientRect()
    return {
      x: x * this.transform.scale + this.transform.offsetX + rect.left,
      y: y * this.transform.scale + this.transform.offsetY + rect.top,
    }
  }

  // 回调设置
  setOnSelectionChange(cb: (ids: string[]) => void): void {
    this.onSelectionChange = cb
  }
  setOnAnnotationCreate(cb: (ann: Annotation2D) => void): void {
    this.onAnnotationCreate = cb
  }
  setOnAnnotationUpdate(cb: (ann: Annotation2D) => void): void {
    this.onAnnotationUpdate = cb
  }

  // 渲染循环
  render(): void {
    const { width, height } = this.canvas
    const dpr = window.devicePixelRatio || 1
    const cssWidth = width / dpr
    const cssHeight = height / dpr

    this.ctx.save()
    this.ctx.setTransform(1, 0, 0, 1, 0, 0)
    this.ctx.clearRect(0, 0, width, height)
    this.ctx.restore()

    // 应用变换
    this.ctx.save()
    this.ctx.translate(this.transform.offsetX, this.transform.offsetY)
    this.ctx.scale(this.transform.scale, this.transform.scale)

    // 绘制网格背景
    this.drawGrid(cssWidth, cssHeight)

    // 绘制标注
    this.annotations.forEach((ann) => this.drawAnnotation(ann))

    // 绘制正在创建的标注
    if (this.currentAnnotation) {
      this.drawTempAnnotation()
    }

    this.ctx.restore()
  }

  private drawGrid(width: number, height: number): void {
    const gridSize = 50 * this.transform.scale
    if (gridSize < 20) return

    this.ctx.strokeStyle = '#1e293b' // Slate-800
    this.ctx.lineWidth = 1 / this.transform.scale
    this.ctx.beginPath()

    for (let x = 0; x <= width; x += gridSize) {
      this.ctx.moveTo(x, 0)
      this.ctx.lineTo(x, height)
    }
    for (let y = 0; y <= height; y += gridSize) {
      this.ctx.moveTo(0, y)
      this.ctx.lineTo(width, y)
    }
    this.ctx.stroke()
  }

  private drawAnnotation(ann: Annotation2D): void {
    const selected = this.selectedIds.has(ann.id)
    const hovered = this.hoveredId === ann.id

    this.ctx.lineWidth = (selected || hovered ? 3 : 2) / this.transform.scale
    this.ctx.strokeStyle = selected ? '#4f46e5' : hovered ? '#6366f1' : ann.color || '#ffffff'
    this.ctx.fillStyle = this.ctx.strokeStyle

    switch (ann.type) {
      case 'bbox':
        this.drawBBox(ann, selected, hovered)
        break
      case 'polygon':
      case 'polyline':
        this.drawPolygon(ann, selected, hovered)
        break
      case 'keypoint':
        this.drawKeypoint(ann, selected, hovered)
        break
      case 'point':
        this.drawPoint(ann, selected, hovered)
        break
    }
  }

  private drawBBox(bbox: BBox2D, selected: boolean, hovered: boolean): void {
    const { x, y, width, height } = bbox

    // 主矩形
    this.ctx.strokeRect(x, y, width, height)

    // 选中/悬停时绘制手柄
    if (selected || hovered) {
      const handles = this.getBBoxHandles(bbox)
      handles.forEach((h) => {
        this.ctx.fillRect(h.x - this.HANDLE_SIZE / 2, h.y - this.HANDLE_SIZE / 2, this.HANDLE_SIZE, this.HANDLE_SIZE)
      })
    }

    // 标签
    this.drawLabel(bbox.label, x, y - 4)
  }

  private drawPolygon(polygon: Polygon2D, selected: boolean, hovered: boolean): void {
    const { points } = polygon
    if (points.length < 2) return

    this.ctx.beginPath()
    this.ctx.moveTo(points[0].x, points[0].y)
    for (let i = 1; i < points.length; i++) {
      this.ctx.lineTo(points[i].x, points[i].y)
    }
    if (polygon.closed) this.ctx.closePath()
    this.ctx.stroke()

    // 顶点
    points.forEach((p, _i) => {
      this.ctx.beginPath()
      this.ctx.arc(p.x, p.y, this.HANDLE_SIZE / 2 / this.transform.scale, 0, Math.PI * 2)
      if (selected || hovered) this.ctx.fill()
      else this.ctx.stroke()
    })

    // 标签
    if (points.length > 0) this.drawLabel(polygon.label, points[0].x, points[0].y - 4)
  }

  private drawKeypoint(kp: Keypoint2D, _selected: boolean, _hovered: boolean): void {
    kp.points.forEach((p) => {
      if (!p.visible) return
      this.ctx.beginPath()
      this.ctx.arc(p.x, p.y, 6 / this.transform.scale, 0, Math.PI * 2)
      this.ctx.fill()
      this.ctx.stroke()

      // 名称
      this.ctx.fillStyle = '#94a3b8'
      this.ctx.font = `10px sans-serif`
      this.ctx.textAlign = 'center'
      this.ctx.fillText(p.name, p.x, p.y - 10 / this.transform.scale)
    })

    if (kp.points.length > 0) this.drawLabel(kp.label, kp.points[0].x, kp.points[0].y - 4)
  }

  private drawPoint(point: PointAnnotation, _selected: boolean, _hovered: boolean): void {
    this.ctx.beginPath()
    this.ctx.arc(point.x, point.y, 8 / this.transform.scale, 0, Math.PI * 2)
    this.ctx.fill()
    this.ctx.stroke()
    this.drawLabel(point.label, point.x, point.y - 12)
  }

  private drawTempAnnotation(): void {
    if (!this.currentAnnotation) return

    this.ctx.strokeStyle = '#4f46e5'
    this.ctx.fillStyle = '#4f46e5'
    this.ctx.lineWidth = 2 / this.transform.scale
    this.ctx.setLineDash([8 / this.transform.scale, 4 / this.transform.scale])

    if (this.currentTool === 'box' && this.tempPoints.length === 2) {
      const [p1, p2] = this.tempPoints
      const x = Math.min(p1.x, p2.x)
      const y = Math.min(p1.y, p2.y)
      const width = Math.abs(p2.x - p1.x)
      const height = Math.abs(p2.y - p1.y)
      this.ctx.strokeRect(x, y, width, height)
    } else if ((this.currentTool === 'polygon' || this.currentTool === 'polyline') && this.tempPoints.length > 0) {
      this.ctx.beginPath()
      this.ctx.moveTo(this.tempPoints[0].x, this.tempPoints[0].y)
      for (let i = 1; i < this.tempPoints.length; i++) {
        this.ctx.lineTo(this.tempPoints[i].x, this.tempPoints[i].y)
      }
      this.ctx.stroke()
      // 当前鼠标位置连线
      if (this.tempPoints.length > 0) {
        const last = this.tempPoints[this.tempPoints.length - 1]
        this.ctx.moveTo(last.x, last.y)
        this.ctx.lineTo(this.lastMouse.x, this.lastMouse.y)
        this.ctx.stroke()
      }
    } else if (this.currentTool === 'point' && this.tempPoints.length === 1) {
      this.ctx.beginPath()
      this.ctx.arc(this.tempPoints[0].x, this.tempPoints[0].y, 6 / this.transform.scale, 0, Math.PI * 2)
      this.ctx.fill()
    } else if (this.currentTool === 'measure' && this.tempPoints.length === 2) {
      const [p1, p2] = this.tempPoints
      this.ctx.beginPath()
      this.ctx.moveTo(p1.x, p1.y)
      this.ctx.lineTo(p2.x, p2.y)
      this.ctx.stroke()
      // 距离文本
      const dist = Math.hypot(p2.x - p1.x, p2.y - p1.y)
      const midX = (p1.x + p2.x) / 2
      const midY = (p1.y + p2.y) / 2
      this.ctx.fillStyle = '#4f46e5'
      this.ctx.font = '12px sans-serif'
      this.ctx.textAlign = 'center'
      this.ctx.fillText(`${dist.toFixed(1)}px`, midX, midY - 4)
    }

    this.ctx.setLineDash([])
  }

  private drawLabel(text: string, x: number, y: number): void {
    this.ctx.font = '12px sans-serif'
    const metrics = this.ctx.measureText(text)
    const padding = 4 / this.transform.scale
    const bgWidth = metrics.width + padding * 2
    const bgHeight = 16 / this.transform.scale

    this.ctx.fillStyle = 'rgba(15, 23, 42, 0.9)'
    this.ctx.fillRect(x - padding, y - bgHeight, bgWidth, bgHeight)
    this.ctx.fillStyle = '#f8fafc'
    this.ctx.textAlign = 'left'
    this.ctx.fillText(text, x, y)
  }

  private getBBoxHandles(bbox: BBox2D): Point2D[] {
    const { x, y, width, height } = bbox
    return [
      { x, y }, // 左上
      { x: x + width, y }, // 右上
      { x, y: y + height }, // 左下
      { x: x + width, y: y + height }, // 右下
      { x: x + width / 2, y }, // 上中
      { x: x + width / 2, y: y + height }, // 下中
      { x, y: y + height / 2 }, // 左中
      { x: x + width, y: y + height / 2 }, // 右中
    ]
  }

  private getHandleAt(point: Point2D, bbox: BBox2D): string | null {
    const handles = this.getBBoxHandles(bbox)
    const threshold = this.HANDLE_SIZE / this.transform.scale
    for (let i = 0; i < handles.length; i++) {
      const h = handles[i]
      if (Math.hypot(point.x - h.x, point.y - h.y) < threshold) {
        return ['tl', 'tr', 'bl', 'br', 'tm', 'bm', 'lm', 'rm'][i]
      }
    }
    return null
  }

  // 事件处理
  private onMouseDown = (e: MouseEvent): void => {
    this.lastMouse = this.screenToCanvas(e.clientX, e.clientY)

    // 右键取消
    if (e.button === 2) {
      this.cancelDrawing()
      return
    }

    // 选择工具
    if (this.currentTool === 'select') {
      this.handleSelectMouseDown(e)
      return
    }

    // 绘图工具
    this.drawing = true
    this.tempPoints.push(this.lastMouse)

    if (this.currentTool === 'box') {
      if (this.tempPoints.length === 2) this.finishDrawing()
    } else if (this.currentTool === 'point') {
      this.finishDrawing()
    }
  }

  private onMouseMove = (e: MouseEvent): void => {
    this.lastMouse = this.screenToCanvas(e.clientX, e.clientY)

    if (this.drawing) {
      this.render()
      return
    }

    if (this.currentTool === 'select') {
      this.handleSelectMouseMove(e)
    }

    this.updateCursor()
  }

  private onMouseUp = (_e: MouseEvent): void => {
    if (this.currentTool === 'select' && this.dragTarget) {
      this.dragTarget = null
      this.dragStart = null
      this.render()
      return
    }

    if (this.drawing && this.currentTool === 'polygon') {
      // 多边形靠右键或双击完成，这里不处理
    }
  }

  private onDoubleClick = (_e: MouseEvent): void => {
    if (this.drawing && (this.currentTool === 'polygon' || this.currentTool === 'polyline')) {
      this.finishDrawing()
    }
  }

  private onWheel = (e: WheelEvent): void => {
    e.preventDefault()
    const zoomFactor = e.deltaY > 0 ? 0.9 : 1.1

    const newScale = Math.max(0.1, Math.min(10, this.transform.scale * zoomFactor))
    const scaleRatio = newScale / this.transform.scale

    this.transform.offsetX = e.clientX - (e.clientX - this.transform.offsetX) * scaleRatio
    this.transform.offsetY = e.clientY - (e.clientY - this.transform.offsetY) * scaleRatio
    this.transform.scale = newScale

    this.render()
  }

  private handleSelectMouseDown(e: MouseEvent): void {
    const point = this.lastMouse
    const annotation = this.hitTest(point)

    if (annotation) {
      this.hoveredId = annotation.id
      const handle = this.getHandleAt(point, annotation as BBox2D)
      if (handle) {
        this.dragTarget = { annotation, handle }
        this.dragStart = { ...point }
      } else {
        this.dragTarget = { annotation }
        this.dragStart = { ...point }
      }

      // 更新选择
      const multi = e.shiftKey
      this.setSelection([annotation.id], multi)
    } else {
      // 点击空白处取消选择
      if (!e.shiftKey) {
        this.setSelection([])
      }
    }
  }

  private handleSelectMouseMove(_e: MouseEvent): void {
    if (!this.dragTarget || !this.dragStart) {
      // 更新悬停
      const point = this.lastMouse
      const annotation = this.hitTest(point)
      if (this.hoveredId !== annotation?.id) {
        this.hoveredId = annotation?.id ?? null
        this.render()
      }
      return
    }

    const point = this.lastMouse
    const dx = (point.x - this.dragStart.x) / this.transform.scale
    const dy = (point.y - this.dragStart.y) / this.transform.scale

    const ann = this.dragTarget.annotation

    if (this.dragTarget.handle && ann.type === 'bbox') {
      // 拖拽手柄调整大小
      this.resizeBBox(ann, this.dragTarget.handle, dx, dy)
    } else {
      // 整体拖拽
      if (ann.type === 'bbox' || ann.type === 'point') {
        ann.x += dx
        ann.y += dy
      } else if (ann.type === 'keypoint') {
        ann.points.forEach((p) => {
          p.x += dx
          p.y += dy
        })
      } else if (ann.type === 'polygon' || ann.type === 'polyline') {
        ann.points.forEach((p) => {
          p.x += dx
          p.y += dy
        })
      }
    }

    this.dragStart = { ...point }
    this.onAnnotationUpdate?.(ann)
    this.render()
  }

  private resizeBBox(bbox: BBox2D, handle: string, dx: number, dy: number): void {
    const { x, y, width, height } = bbox
    let nx = x, ny = y, nw = width, nh = height

    if (handle.includes('l')) { nx += dx; nw -= dx }
    if (handle.includes('r')) { nw += dx }
    if (handle.includes('t')) { ny += dy; nh -= dy }
    if (handle.includes('b')) { nh += dy }
    if (handle === 'tm') { ny += dy; nh -= dy }
    if (handle === 'bm') { nh += dy }
    if (handle === 'lm') { nx += dx; nw -= dx }
    if (handle === 'rm') { nw += dx }

    // 最小尺寸限制
    const minSize = this.MIN_BOX_SIZE / this.transform.scale
    if (nw < minSize) { if (handle.includes('l')) nx = x + width - minSize; else nw = minSize }
    if (nh < minSize) { if (handle.includes('t')) ny = y + height - minSize; else nh = minSize }

    bbox.x = nx; bbox.y = ny; bbox.width = nw; bbox.height = nh
  }

  private hitTest(point: Point2D): Annotation2D | null {
    // 从后往前检测（上层优先）
    const annotations = Array.from(this.annotations.values()).reverse()
    for (const ann of annotations) {
      if (this.pointInAnnotation(point, ann)) return ann
    }
    return null
  }

  private pointInAnnotation(point: Point2D, ann: Annotation2D): boolean {
    switch (ann.type) {
      case 'bbox':
        return (
          point.x >= ann.x &&
          point.x <= ann.x + ann.width &&
          point.y >= ann.y &&
          point.y <= ann.y + ann.height
        )
      case 'polygon':
      case 'polyline':
        return this.pointInPolygon(point, ann.points)
      case 'keypoint':
        // For keypoints, check if near any point
        return ann.points.some((p) => Math.hypot(p.x - point.x, p.y - point.y) < 10 / this.transform.scale)
      case 'point':
        return Math.hypot(ann.x - point.x, ann.y - point.y) < 10 / this.transform.scale
      default:
        return false
    }
  }

  private pointInPolygon(point: Point2D, polygon: Point2D[]): boolean {
    let inside = false
    for (let i = 0, j = polygon.length - 1; i < polygon.length; j = i++) {
      const pi = polygon[i], pj = polygon[j]
      if (pi.y > point.y !== pj.y > point.y &&
          point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x) {
        inside = !inside
      }
    }
    return inside
  }

  private finishDrawing(): void {
    if (!this.currentAnnotation) return

    let annotation: Annotation2D

    if (this.currentTool === 'box' && this.tempPoints.length === 2) {
      const [p1, p2] = this.tempPoints
      annotation = {
        id: crypto.randomUUID(),
        type: 'bbox',
        x: Math.min(p1.x, p2.x),
        y: Math.min(p1.y, p2.y),
        width: Math.abs(p2.x - p1.x),
        height: Math.abs(p2.y - p1.y),
        label: 'Object',
        color: '#4f46e5',
      }
    } else if ((this.currentTool === 'polygon' || this.currentTool === 'polyline') && this.tempPoints.length >= 3) {
      annotation = {
        id: crypto.randomUUID(),
        type: this.currentTool === 'polygon' ? 'polygon' : 'polyline',
        points: [...this.tempPoints],
        label: 'Object',
        color: '#10b981',
        closed: this.currentTool === 'polygon',
      }
    } else if (this.currentTool === 'point' && this.tempPoints.length === 1) {
      annotation = {
        id: crypto.randomUUID(),
        type: 'point',
        x: this.tempPoints[0].x,
        y: this.tempPoints[0].y,
        label: 'Point',
        color: '#f59e0b',
      } as any
    } else {
      this.cancelDrawing()
      return
    }

    this.annotations.set(annotation.id, annotation)
    this.onAnnotationCreate?.(annotation)

    this.cancelDrawing()
    this.setSelection([annotation.id])
  }

  private cancelDrawing(): void {
    this.drawing = false
    this.tempPoints = []
    this.currentAnnotation = null
    this.render()
  }

  private updateCursor(): void {
    const cursors: Record<ToolType, string> = {
      select: 'default',
      box: 'crosshair',
      polygon: 'crosshair',
      polyline: 'crosshair',
      point: 'crosshair',
      keypoint: 'crosshair',
      measure: 'crosshair',
    }
    this.canvas.style.cursor = cursors[this.currentTool] || 'default'
  }

  /** 清理资源 */
  dispose(): void {
    this.canvas.removeEventListener('mousedown', this.onMouseDown)
    this.canvas.removeEventListener('mousemove', this.onMouseMove)
    this.canvas.removeEventListener('mouseup', this.onMouseUp)
    this.canvas.removeEventListener('dblclick', this.onDoubleClick)
    this.canvas.removeEventListener('wheel', this.onWheel)
    window.removeEventListener('resize', this.onResize)
  }
}