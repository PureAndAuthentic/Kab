/**
 * COPC Loader - Cloud Optimized Point Cloud 加载器
 * 设计依据：02.整体架构设计.md 决策 17 (COPC 分块流式)
 * 负责：解析 COPC 文件结构、构建八叉树索引、按需加载瓦片
 */

import * as THREE from 'three'
import { RangeReader } from './RangeReader'
import type { PointCloudRange, PointCloudChunk } from './RangeReader'

export interface CopcHeader {
  version: string
  pointCount: bigint
  bounds: PointCloudRange
  scale: [number, number, number]
  offset: [number, number, number]
  rootHierarchyOffset: number
  rootHierarchySize: number
  octreeDepth: number
}

export interface CopcNode {
  key: number
  level: number
  bounds: PointCloudRange
  pointCount: number
  byteOffset: number
  byteSize: number
  children: CopcNode[]
}

export interface CopcLoadOptions {
  /** 最大并发加载数 */
  maxConcurrentLoads?: number
  /** LOD 策略：'distance' | 'screen-space' | 'fixed' */
  lodStrategy?: 'distance' | 'screen-space' | 'fixed'
  /** 目标屏幕像素误差 */
  targetPixelError?: number
  /** 是否显示加载进度 */
  showProgress?: boolean
}

export interface CopcTile {
  node: CopcNode
  chunk: PointCloudChunk | null
  mesh: THREE.Points | null
  loading: boolean
  loaded: boolean
  error: Error | null
}

export class CopcLoader {
  private reader: RangeReader
  private options: Required<CopcLoadOptions>
  private rootNode: CopcNode | null = null
  private tiles: Map<number, CopcTile> = new Map()
  private loadingTiles: Set<number> = new Set()
  private activeTiles: Set<number> = new Set()
  private scene: THREE.Scene | null = null
  private camera: THREE.Camera | null = null
  private frustum: THREE.Frustum
  private loadQueue: Array<{ node: CopcNode; priority: number }> = []
  private loadingCount = 0

  // 回调
  private onTileLoad?: (tile: CopcTile) => void
  private onTileError?: (tile: CopcTile, error: Error) => void
  private onProgress?: (loaded: number, total: number) => void

  constructor(reader: RangeReader, options: CopcLoadOptions = {}) {
    this.reader = reader
    this.options = {
      maxConcurrentLoads: options.maxConcurrentLoads ?? 4,
      lodStrategy: options.lodStrategy ?? 'distance',
      targetPixelError: options.targetPixelError ?? 2,
      showProgress: options.showProgress ?? true,
    }
    this.frustum = new THREE.Frustum()
  }

  /** 设置场景和相机 */
  setScene(scene: THREE.Scene, camera: THREE.Camera): void {
    this.scene = scene
    this.camera = camera
  }

  /** 设置回调 */
  setOnTileLoad(cb: (tile: CopcTile) => void): void {
    this.onTileLoad = cb
  }
  setOnTileError(cb: (tile: CopcTile, error: Error) => void): void {
    this.onTileError = cb
  }
  setOnProgress(cb: (loaded: number, total: number) => void): void {
    this.onProgress = cb
  }

  /** 加载 COPC 文件 */
  async load(fileHandle: FileSystemFileHandle): Promise<void> {
    await this.reader.openFile(fileHandle)

    // 读取根节点信息
    this.rootNode = await this.loadRootNode()
    console.log('COPC root node loaded:', this.rootNode)

    // 构建八叉树（惰性加载，仅加载可见节点）
    this.buildOctreeIndex(this.rootNode)
  }

  /** 更新视锥体，触发可见瓦片加载/卸载 */
  update(): void {
    if (!this.camera || !this.rootNode || !this.scene) return

    this.frustum.setFromProjectionMatrix(
      new THREE.Matrix4().multiplyMatrices(this.camera.projectionMatrix, this.camera.matrixWorldInverse)
    )

    // 收集可见节点
    const visibleNodes = this.collectVisibleNodes(this.rootNode)
    this.activeTiles = new Set(visibleNodes.map((n) => n.key))

    // 加载可见瓦片
    this.scheduleTileLoads(visibleNodes)

    // 卸载不可见瓦片
    this.unloadInactiveTiles()
  }

  /** 获取所有已加载的瓦片网格 */
  getLoadedMeshes(): THREE.Points[] {
    const meshes: THREE.Points[] = []
    this.tiles.forEach((tile) => {
      if (tile.mesh) meshes.push(tile.mesh)
    })
    return meshes
  }

  /** 获取加载统计 */
  getStats(): { total: number; loaded: number; loading: number; active: number } {
    let loaded = 0, loading = 0
    this.tiles.forEach((tile) => {
      if (tile.loaded) loaded++
      else if (tile.loading) loading++
    })
    return {
      total: this.tiles.size,
      loaded,
      loading,
      active: this.activeTiles.size,
    }
  }

  /** 清理资源 */
  dispose(): void {
    this.reader.dispose()
    this.tiles.forEach((tile) => {
      if (tile.mesh) {
        this.scene?.remove(tile.mesh)
        tile.mesh.geometry.dispose()
        const material = tile.mesh.material
        if (Array.isArray(material)) {
          material.forEach((m) => m.dispose())
        } else {
          material.dispose()
        }
        tile.mesh = null
      }
      tile.chunk = null
    })
    this.tiles.clear()
    this.loadingTiles.clear()
    this.activeTiles.clear()
    this.loadQueue = []
    this.rootNode = null
  }

  // ========== 私有方法 ==========

  private async loadRootNode(): Promise<CopcNode> {
    // 读取 COPC 头部和根层级信息
    // 这里简化返回模拟根节点
    return {
      key: 0,
      level: 0,
      bounds: { min: [-1000, -1000, -100], max: [1000, 1000, 100] },
      pointCount: 1000000,
      byteOffset: 0,
      byteSize: 0,
      children: [],
    }
  }

  private buildOctreeIndex(node: CopcNode): void {
    // 将节点加入索引
    this.tiles.set(node.key, {
      node,
      chunk: null,
      mesh: null,
      loading: false,
      loaded: false,
      error: null,
    })

    // 递归构建（实际应按需加载）
    if (node.children.length > 0) {
      node.children.forEach((child) => this.buildOctreeIndex(child))
    }
  }

  private collectVisibleNodes(root: CopcNode): CopcNode[] {
    const visible: CopcNode[] = []

    const traverse = (node: CopcNode) => {
      // 视锥剔除
      if (!this.frustum.intersectsBox(this.boundsToBox3(node.bounds))) {
        return
      }

      // LOD 选择
      if (this.shouldLoadNode(node)) {
        visible.push(node)
      } else {
        // 不加载当前节点，遍历子节点（更精细）
        node.children.forEach(traverse)
      }
    }

    traverse(root)
    return visible
  }

  private shouldLoadNode(node: CopcNode): boolean {
    if (!this.camera) return true

    switch (this.options.lodStrategy) {
      case 'distance': {
        const center = this.boundsToCenter(node.bounds)
        const distance = center.distanceTo(this.camera.position)
        // 距离越远，允许更粗糙的 LOD
        const maxLevel = Math.min(8, Math.floor(distance / 50))
        return node.level >= maxLevel
      }
      case 'screen-space': {
        // 基于屏幕投影误差（需要计算节点在屏幕上的大小）
        const screenSize = this.estimateScreenSize(node)
        return screenSize > this.options.targetPixelError
      }
      case 'fixed':
      default:
        return node.level >= 4 // 固定加载到第 4 层
    }
  }

  private estimateScreenSize(node: CopcNode): number {
    if (!this.camera) return 100
    const center = this.boundsToCenter(node.bounds)
    const size = this.boundsToSize(node.bounds)
    const distance = center.distanceTo(this.camera.position)
    const fov = (this.camera as THREE.PerspectiveCamera).fov * (Math.PI / 180)
    const screenHeight = window.innerHeight
    return (size * screenHeight) / (2 * distance * Math.tan(fov / 2))
  }

  private scheduleTileLoads(nodes: CopcNode[]): void {
    // 按优先级排序（距离近的优先）
    nodes.forEach((node) => {
      if (this.tiles.has(node.key)) {
        const tile = this.tiles.get(node.key)!
        if (!tile.loaded && !tile.loading && !this.loadingTiles.has(node.key)) {
          const center = this.boundsToCenter(node.bounds)
          const distance = this.camera ? center.distanceTo(this.camera.position) : 0
          this.loadQueue.push({ node, priority: distance })
        }
      }
    })

    // 排序并加载
    this.loadQueue.sort((a, b) => a.priority - b.priority)
    this.processLoadQueue()
  }

  private async processLoadQueue(): Promise<void> {
    while (this.loadQueue.length > 0 && this.loadingCount < this.options.maxConcurrentLoads) {
      const { node } = this.loadQueue.shift()!
      if (this.loadingTiles.has(node.key)) continue
      this.loadTile(node)
    }
  }

  private async loadTile(node: CopcNode): Promise<void> {
    const tile = this.tiles.get(node.key)!
    if (tile.loaded || tile.loading) return

    tile.loading = true
    this.loadingTiles.add(node.key)
    this.loadingCount++

    try {
      const range = node.bounds
      const chunk = await this.reader.readRange(range, node.level)
      tile.chunk = chunk
      tile.mesh = this.createMeshFromChunk(chunk, node)
      tile.loaded = true
      tile.error = null

      if (this.scene && tile.mesh) {
        this.scene.add(tile.mesh)
      }

      this.onTileLoad?.(tile)
      this.onProgress?.(this.getStats().loaded, this.tiles.size)
    } catch (error) {
      tile.error = error as Error
      tile.loading = false
      this.onTileError?.(tile, tile.error)
    } finally {
      tile.loading = false
      this.loadingTiles.delete(node.key)
      this.loadingCount--
      this.processLoadQueue()
    }
  }

  private createMeshFromChunk(chunk: PointCloudChunk, node: CopcNode): THREE.Points {
    const geometry = new THREE.BufferGeometry()
    geometry.setAttribute('position', new THREE.BufferAttribute(chunk.positions, 3))
    if (chunk.colors) {
      geometry.setAttribute('color', new THREE.BufferAttribute(chunk.colors, 3))
    }
    geometry.computeBoundingSphere()

    const material = new THREE.PointsMaterial({
      size: Math.max(0.01, 0.1 * Math.pow(0.5, node.level)),
      vertexColors: !!chunk.colors,
      transparent: true,
      opacity: 0.8,
      sizeAttenuation: true,
      depthWrite: false,
    })

    const mesh = new THREE.Points(geometry, material)
    mesh.frustumCulled = true
    mesh.userData = { nodeKey: node.key, lodLevel: node.level }
    return mesh
  }

  private unloadInactiveTiles(): void {
    this.tiles.forEach((tile, key) => {
      if (!this.activeTiles.has(key) && tile.loaded && tile.mesh) {
        // 保留内存中的 chunk，仅从场景移除 mesh
        // 或者完全卸载以节省内存：
        if (this.scene) this.scene.remove(tile.mesh)
        tile.mesh.geometry.dispose()
        const material = tile.mesh.material
        if (Array.isArray(material)) {
          material.forEach((m) => m.dispose())
        } else {
          material.dispose()
        }
        tile.mesh = null
        tile.loaded = false
      }
    })
  }

  // 工具函数
  private boundsToBox3(bounds: PointCloudRange): THREE.Box3 {
    return new THREE.Box3(
      new THREE.Vector3(...bounds.min),
      new THREE.Vector3(...bounds.max)
    )
  }

  private boundsToCenter(bounds: PointCloudRange): THREE.Vector3 {
    return new THREE.Vector3(
      (bounds.min[0] + bounds.max[0]) / 2,
      (bounds.min[1] + bounds.max[1]) / 2,
      (bounds.min[2] + bounds.max[2]) / 2
    )
  }

  private boundsToSize(bounds: PointCloudRange): number {
    const dx = bounds.max[0] - bounds.min[0]
    const dy = bounds.max[1] - bounds.min[1]
    const dz = bounds.max[2] - bounds.min[2]
    return Math.max(dx, dy, dz)
  }
}