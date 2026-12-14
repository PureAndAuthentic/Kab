/**
 * Three.js 场景桥接器
 * 设计依据：原型 workbench.html - 裸 Three.js 渲染管线
 * 负责：场景初始化、相机控制、点云/3D框渲染、帧切换、拾取
 */

import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'

export interface SceneBridgeOptions {
  canvas: HTMLCanvasElement
  antialias?: boolean
  alpha?: boolean
}

export interface PointCloudData {
  positions: Float32Array // [x, y, z, x, y, z, ...]
  colors?: Float32Array   // [r, g, b, r, g, b, ...]
  intensities?: Float32Array
  timestamps?: Float32Array
}

export interface Cuboid3D {
  id: string
  center: THREE.Vector3
  dimensions: THREE.Vector3 // width, height, length
  rotation: THREE.Euler // yaw, pitch, roll
  label: string
  color?: number
  selected?: boolean
}

export interface FrameData {
  frameIndex: number
  timestamp: number
  pointCloud?: PointCloudData
  cuboids: Cuboid3D[]
}

export class SceneBridge {
  private canvas: HTMLCanvasElement
  private renderer: THREE.WebGLRenderer
  private scene: THREE.Scene
  private camera: THREE.PerspectiveCamera
  private controls: OrbitControls

  // 场景对象
  private pointCloudMesh: THREE.Points | null = null
  private pointCloudGeometry: THREE.BufferGeometry | null = null
  private cuboidMeshes: Map<string, THREE.Group> = new Map()
  private cuboidLabelSprites: Map<string, THREE.Sprite> = new Map()
  private gridHelper: THREE.GridHelper
  private axesHelper: THREE.AxesHelper

  // 交互状态
  private raycaster: THREE.Raycaster
  private mouse: THREE.Vector2
  private selectedObjectId: string | null = null
  private hoveredObjectId: string | null = null

  // 回调
  private onObjectSelect?: (id: string | null, multi: boolean) => void
  private onObjectHover?: (id: string | null) => void

  constructor(options: SceneBridgeOptions) {
    this.canvas = options.canvas
    this.renderer = new THREE.WebGLRenderer({
      canvas: this.canvas,
      antialias: options.antialias ?? true,
      alpha: options.alpha ?? true,
      powerPreference: 'high-performance',
    })
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
    this.renderer.setSize(this.canvas.clientWidth, this.canvas.clientHeight)
    this.renderer.shadowMap.enabled = false
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping
    this.renderer.toneMappingExposure = 1

    this.scene = new THREE.Scene()
    this.scene.background = new THREE.Color(0x0f172a) // Slate-950

    // 相机
    this.camera = new THREE.PerspectiveCamera(60, this.canvas.clientWidth / this.canvas.clientHeight, 0.1, 5000)
    this.camera.position.set(0, 5, 15)
    this.camera.lookAt(0, 0, 0)

    // 控制器
    this.controls = new OrbitControls(this.camera, this.canvas)
    this.controls.enableDamping = true
    this.controls.dampingFactor = 0.05
    this.controls.enablePan = true
    this.controls.minDistance = 1
    this.controls.maxDistance = 200
    this.controls.target.set(0, 0, 0)

    // 网格和坐标轴
    this.gridHelper = new THREE.GridHelper(100, 100, 0x334155, 0x1e293b)
    this.scene.add(this.gridHelper)

    this.axesHelper = new THREE.AxesHelper(5)
    this.scene.add(this.axesHelper)

    // 光照
    this.setupLights()

    // 拾取
    this.raycaster = new THREE.Raycaster()
    this.mouse = new THREE.Vector2()

    // 事件绑定
    this.bindEvents()

    // 处理窗口大小变化
    window.addEventListener('resize', this.onResize)
  }

  private setupLights(): void {
    // 环境光
    const ambient = new THREE.AmbientLight(0xffffff, 0.6)
    this.scene.add(ambient)

    // 主方向光
    const dirLight = new THREE.DirectionalLight(0xffffff, 1.2)
    dirLight.position.set(10, 20, 10)
    dirLight.castShadow = false
    this.scene.add(dirLight)

    // 补光
    const fillLight = new THREE.DirectionalLight(0xffffff, 0.4)
    fillLight.position.set(-10, 10, -10)
    this.scene.add(fillLight)
  }

  private bindEvents(): void {
    this.canvas.addEventListener('mousemove', this.onMouseMove)
    this.canvas.addEventListener('click', this.onClick)
    this.canvas.addEventListener('wheel', this.onWheel, { passive: false })
    this.canvas.addEventListener('contextmenu', (e) => e.preventDefault())
  }

  private onMouseMove = (event: MouseEvent): void => {
    const rect = this.canvas.getBoundingClientRect()
    this.mouse.x = ((event.clientX - rect.left) / rect.width) * 2 - 1
    this.mouse.y = -((event.clientY - rect.top) / rect.height) * 2 + 1

    this.updateHover()
  }

  private onClick = (event: MouseEvent): void => {
    const rect = this.canvas.getBoundingClientRect()
    this.mouse.x = ((event.clientX - rect.left) / rect.width) * 2 - 1
    this.mouse.y = -((event.clientY - rect.top) / rect.height) * 2 + 1

    this.updateSelection(event.shiftKey)
  }

  private onWheel = (_event: WheelEvent): void => {
    // OrbitControls 已处理滚轮缩放
  }

  private onResize = (): void => {
    const width = this.canvas.clientWidth
    const height = this.canvas.clientHeight
    this.camera.aspect = width / height
    this.camera.updateProjectionMatrix()
    this.renderer.setSize(width, height)
  }

  private updateHover(): void {
    this.raycaster.setFromCamera(this.mouse, this.camera)

    // 检测 3D 框
    const cuboidObjects: THREE.Object3D[] = []
    this.cuboidMeshes.forEach((group) => {
      group.traverse((child) => {
        if (child instanceof THREE.Mesh) cuboidObjects.push(child)
      })
    })

    const intersects = this.raycaster.intersectObjects(cuboidObjects, true)

    let hoveredId: string | null = null
    if (intersects.length > 0) {
      // 找到所属的 Group
      let parent = intersects[0].object.parent
      while (parent && !this.cuboidMeshes.has(parent.userData?.id ?? '')) {
        parent = parent.parent
      }
      if (parent) hoveredId = parent.userData.id
    }

    if (hoveredId !== this.hoveredObjectId) {
      this.hoveredObjectId = hoveredId
      this.updateCuboidHighlight()
      this.onObjectHover?.(hoveredId)
    }
  }

  private updateSelection(multi: boolean): void {
    this.raycaster.setFromCamera(this.mouse, this.camera)

    const cuboidObjects: THREE.Object3D[] = []
    this.cuboidMeshes.forEach((group) => {
      group.traverse((child) => {
        if (child instanceof THREE.Mesh) cuboidObjects.push(child)
      })
    })

    const intersects = this.raycaster.intersectObjects(cuboidObjects, true)

    let selectedId: string | null = null
    if (intersects.length > 0) {
      let parent = intersects[0].object.parent
      while (parent && !this.cuboidMeshes.has(parent.userData?.id ?? '')) {
        parent = parent.parent
      }
      if (parent) selectedId = parent.userData.id
    }

    this.selectedObjectId = selectedId
    this.updateCuboidHighlight()
    this.onObjectSelect?.(selectedId, multi)
  }

  private updateCuboidHighlight(): void {
    this.cuboidMeshes.forEach((group, id) => {
      const isSelected = id === this.selectedObjectId
      const isHovered = id === this.hoveredObjectId && !isSelected

      group.traverse((child) => {
        if (child instanceof THREE.Mesh && child.material) {
          const mat = child.material as THREE.MeshStandardMaterial
          if (isSelected) {
            mat.emissive.setHex(0x4f46e5) // Primary
            mat.emissiveIntensity = 0.3
          } else if (isHovered) {
            mat.emissive.setHex(0x6366f1)
            mat.emissiveIntensity = 0.15
          } else {
            mat.emissive.setHex(0x000000)
            mat.emissiveIntensity = 0
          }
        }
      })

      // 更新标签显示
      const sprite = this.cuboidLabelSprites.get(id)
      if (sprite) {
        sprite.visible = isSelected || isHovered
        if (isSelected) sprite.material.color.setHex(0x4f46e5)
        else if (isHovered) sprite.material.color.setHex(0x6366f1)
        else sprite.material.color.setHex(0xffffff)
      }
    })
  }

  /** 初始化完成后调用 */
  async init(): Promise<void> {
    // 预热着色器等
    await this.renderer.compileAsync(this.scene, this.camera)
  }

  /** 加载帧数据 */
  loadFrame(frameData: FrameData): void {
    // 加载点云
    if (frameData.pointCloud) {
      this.updatePointCloud(frameData.pointCloud)
    }

    // 加载 3D 框
    this.updateCuboids(frameData.cuboids)
  }

  private updatePointCloud(data: PointCloudData): void {
    if (!this.pointCloudGeometry) {
      this.pointCloudGeometry = new THREE.BufferGeometry()
      this.pointCloudGeometry.setAttribute('position', new THREE.BufferAttribute(data.positions, 3))
      if (data.colors) {
        this.pointCloudGeometry.setAttribute('color', new THREE.BufferAttribute(data.colors, 3))
      }

      const material = new THREE.PointsMaterial({
        size: 0.05,
        vertexColors: !!data.colors,
        transparent: true,
        opacity: 0.8,
        sizeAttenuation: true,
      })

      this.pointCloudMesh = new THREE.Points(this.pointCloudGeometry, material)
      this.pointCloudMesh.frustumCulled = false // 点云通常很大，避免视锥剔除问题
      this.scene.add(this.pointCloudMesh)
    } else {
      this.pointCloudGeometry.setAttribute('position', new THREE.BufferAttribute(data.positions, 3))
      this.pointCloudGeometry.attributes.position.needsUpdate = true
      if (data.colors) {
        this.pointCloudGeometry.setAttribute('color', new THREE.BufferAttribute(data.colors, 3))
        this.pointCloudGeometry.attributes.color.needsUpdate = true
      }
      this.pointCloudGeometry.computeBoundingSphere()
    }
  }

  private updateCuboids(cuboids: Cuboid3D[]): void {
    // 移除不存在的
    const currentIds = new Set(cuboids.map((c) => c.id))
    this.cuboidMeshes.forEach((group, id) => {
      if (!currentIds.has(id)) {
        this.scene.remove(group)
        const sprite = this.cuboidLabelSprites.get(id)
        if (sprite) {
          this.scene.remove(sprite)
          this.cuboidLabelSprites.delete(id)
        }
        this.cuboidMeshes.delete(id)
      }
    })

    // 更新或创建
    cuboids.forEach((cuboid) => {
      let group = this.cuboidMeshes.get(cuboid.id)
      let sprite = this.cuboidLabelSprites.get(cuboid.id)

      if (!group) {
        group = this.createCuboidMesh(cuboid)
        this.cuboidMeshes.set(cuboid.id, group)
        this.scene.add(group)
      } else {
        this.updateCuboidMesh(group, cuboid)
      }

      if (!sprite) {
        sprite = this.createLabelSprite(cuboid)
        this.cuboidLabelSprites.set(cuboid.id, sprite)
        this.scene.add(sprite)
      } else {
        this.updateLabelSprite(sprite, cuboid)
      }
    })
  }

  private createCuboidMesh(cuboid: Cuboid3D): THREE.Group {
    const group = new THREE.Group()
    group.userData = { id: cuboid.id }

    const { x: width, y: height, z: length } = cuboid.dimensions
    const geometry = new THREE.BoxGeometry(width, height, length)

    const color = cuboid.color ?? this.labelToColor(cuboid.label)
    const material = new THREE.MeshStandardMaterial({
      color,
      transparent: true,
      opacity: 0.7,
      metalness: 0.2,
      roughness: 0.6,
    })

    // 线框
    const edges = new THREE.EdgesGeometry(geometry)
    const lineMaterial = new THREE.LineBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.5 })
    const wireframe = new THREE.LineSegments(edges, lineMaterial)

    const mesh = new THREE.Mesh(geometry, material)
    mesh.castShadow = false
    mesh.receiveShadow = false
    group.add(mesh)
    group.add(wireframe)

    // 位置和旋转
    group.position.copy(cuboid.center)
    group.rotation.copy(cuboid.rotation)
    group.rotation.order = 'YXZ' // Yaw-Pitch-Roll

    return group
  }

  private updateCuboidMesh(group: THREE.Group, cuboid: Cuboid3D): void {
    group.position.copy(cuboid.center)
    group.rotation.copy(cuboid.rotation)

    const mesh = group.children[0] as THREE.Mesh
    if (mesh) {
      // Three.js BoxGeometry 参数顺序：width, height, depth
      // 这里需要重新创建几何体或使用 scale
      group.scale.set(1, 1, 1) // 重置 scale
      // 简单起见，重新创建几何体（实际项目可优化为缓存几何体）
      group.remove(mesh)
      group.remove(group.children[1]) // wireframe
      const newGroup = this.createCuboidMesh(cuboid)
      group.copy(newGroup)
    }
  }

  private createLabelSprite(cuboid: Cuboid3D): THREE.Sprite {
    const canvas = document.createElement('canvas')
    const ctx = canvas.getContext('2d')!
    canvas.width = 256
    canvas.height = 64
    ctx.fillStyle = 'rgba(15, 23, 42, 0.9)'
    ctx.fillRect(0, 0, 256, 64)
    ctx.strokeStyle = '#4f46e5'
    ctx.lineWidth = 2
    ctx.strokeRect(1, 1, 254, 62)
    ctx.font = 'bold 24px sans-serif'
    ctx.fillStyle = '#f8fafc'
    ctx.textAlign = 'center'
    ctx.fillText(`${cuboid.label}`, 128, 40)

    const texture = new THREE.CanvasTexture(canvas)
    texture.needsUpdate = true

    const material = new THREE.SpriteMaterial({ map: texture, transparent: true, depthTest: false })
    const sprite = new THREE.Sprite(material)
    sprite.scale.set(4, 1, 1)
    sprite.visible = false
    sprite.renderOrder = 1000

    return sprite
  }

  private updateLabelSprite(sprite: THREE.Sprite, cuboid: Cuboid3D): void {
    sprite.position.copy(cuboid.center)
    sprite.position.y += cuboid.dimensions.y / 2 + 1.5
  }

  private labelToColor(label: string): number {
    // 简单的标签到颜色映射
    const colors: Record<string, number> = {
      Car: 0x4f46e5,
      Truck: 0x06b6d4,
      Bus: 0x8b5cf6,
      Pedestrian: 0x10b981,
      Cyclist: 0xf59e0b,
      Motorcyclist: 0xef4444,
      TrafficCone: 0xf97316,
      Barrier: 0x64748b,
    }
    return colors[label] ?? 0x6366f1
  }

  /** 渲染一帧 */
  render(): void {
    this.controls.update()
    this.renderer.render(this.scene, this.camera)
  }

  /** 设置选择回调 */
  setOnObjectSelect(callback: (id: string | null, multi: boolean) => void): void {
    this.onObjectSelect = callback
  }

  /** 设置悬停回调 */
  setOnObjectHover(callback: (id: string | null) => void): void {
    this.onObjectHover = callback
  }

  /** 重置相机 */
  resetCamera(): void {
    this.camera.position.set(0, 5, 15)
    this.controls.target.set(0, 0, 0)
    this.controls.update()
  }

  /** 聚焦到对象 */
  focusObject(id: string): void {
    const group = this.cuboidMeshes.get(id)
    if (group) {
      const box = new THREE.Box3().setFromObject(group)
      const center = box.getCenter(new THREE.Vector3())
      const size = box.getSize(new THREE.Vector3())
      const maxDim = Math.max(size.x, size.y, size.z)
      const distance = maxDim * 3

      this.controls.target.lerp(center, 0.3)
      const direction = new THREE.Vector3().subVectors(this.camera.position, this.controls.target).normalize()
      this.camera.position.lerp(center.clone().add(direction.multiplyScalar(distance)), 0.3)
    }
  }

  /** 设置点云可见性 */
  setPointCloudVisible(visible: boolean): void {
    if (this.pointCloudMesh) this.pointCloudMesh.visible = visible
  }

  /** 设置 3D 框可见性 */
  setCuboidsVisible(visible: boolean): void {
    this.cuboidMeshes.forEach((group) => (group.visible = visible))
    this.cuboidLabelSprites.forEach((sprite) => (sprite.visible = visible))
  }

  /** 清理资源 */
  dispose(): void {
    window.removeEventListener('resize', this.onResize)
    this.canvas.removeEventListener('mousemove', this.onMouseMove)
    this.canvas.removeEventListener('click', this.onClick)
    this.canvas.removeEventListener('wheel', this.onWheel)

    this.cuboidMeshes.forEach((group) => {
      group.traverse((child) => {
        if (child instanceof THREE.Mesh) {
          child.geometry.dispose()
          const material = child.material
          if (Array.isArray(material)) {
            material.forEach((m) => m.dispose())
          } else {
            material.dispose()
          }
        }
      })
      this.scene.remove(group)
    })
    this.cuboidMeshes.clear()

    this.cuboidLabelSprites.forEach((sprite) => {
      sprite.material.map?.dispose()
      sprite.material.dispose()
      this.scene.remove(sprite)
    })
    this.cuboidLabelSprites.clear()

    if (this.pointCloudMesh) {
      this.pointCloudMesh.geometry.dispose()
      const pcMaterial = this.pointCloudMesh.material
      if (Array.isArray(pcMaterial)) {
        pcMaterial.forEach((m) => m.dispose())
      } else {
        pcMaterial.dispose()
      }
      this.scene.remove(this.pointCloudMesh)
      this.pointCloudMesh = null
    }
    this.pointCloudGeometry?.dispose()

    this.gridHelper.geometry.dispose()
    const gridMaterial = this.gridHelper.material
    if (Array.isArray(gridMaterial)) {
      gridMaterial.forEach((m) => m.dispose())
    } else {
      gridMaterial.dispose()
    }
    this.axesHelper.geometry.dispose()
    const axesMaterial = this.axesHelper.material
    if (Array.isArray(axesMaterial)) {
      axesMaterial.forEach((m) => m.dispose())
    } else {
      axesMaterial.dispose()
    }

    this.controls.dispose()
    this.renderer.dispose()
  }
}