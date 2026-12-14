/**
 * Range Reader - 点云范围读取器
 * 设计依据：02.整体架构设计.md 决策 17 (COPC/LAZ 分块流式)
 * 负责：从 COPC/LAZ 文件按范围读取点云数据，支持分级细节 (LOD)
 */

import * as THREE from 'three'

export interface PointCloudRange {
  min: [number, number, number]
  max: [number, number, number]
}

export interface PointCloudChunk {
  positions: Float32Array
  colors?: Float32Array
  intensities?: Float32Array
  count: number
  lodLevel: number
  bounds: PointCloudRange
}

export interface RangeReaderOptions {
  /** 最大每次读取点数 */
  maxPointsPerChunk?: number
  /** 是否启用 Web Worker */
  useWorker?: boolean
  /** Worker 脚本路径 */
  workerUrl?: string
}

export class RangeReader {
  private options: Required<RangeReaderOptions>
  private worker: Worker | null = null
  private pendingRequests: Map<number, { resolve: (chunk: PointCloudChunk) => void; reject: (err: Error) => void }> = new Map()
  private requestId = 0
  private fileHandle: FileSystemFileHandle | null = null

  constructor(options: RangeReaderOptions = {}) {
    this.options = {
      maxPointsPerChunk: options.maxPointsPerChunk ?? 100000,
      useWorker: options.useWorker ?? true,
      workerUrl: options.workerUrl ?? '/workers/pointcloud-worker.js',
    }
  }

  /** 初始化 Worker */
  async init(): Promise<void> {
    if (this.options.useWorker && typeof Worker !== 'undefined') {
      try {
        this.worker = new Worker(this.options.workerUrl, { type: 'module' })
        this.worker.onmessage = this.onWorkerMessage.bind(this)
        this.worker.onerror = (err) => console.error('PointCloud Worker error:', err)
      } catch (e) {
        console.warn('Failed to create worker, falling back to main thread:', e)
        this.worker = null
      }
    }
  }

  /** 打开文件（使用 File System Access API） */
  async openFile(fileHandle: FileSystemFileHandle): Promise<void> {
    this.fileHandle = fileHandle
    const file = await fileHandle.getFile()

    // 解析文件头，获取边界信息等
    const header = await this.parseHeader(file)
    console.log('PointCloud header:', header)

    if (this.worker) {
      this.worker.postMessage({ type: 'init', fileHandle, header })
    }
  }

  /** 读取指定范围的点云 */
  async readRange(range: PointCloudRange, lodLevel = 0): Promise<PointCloudChunk> {
    if (this.worker) {
      return new Promise((resolve, reject) => {
        const id = ++this.requestId
        this.pendingRequests.set(id, { resolve, reject })
        this.worker!.postMessage({ type: 'readRange', id, range, lodLevel })
      })
    }

    // 主线程回退实现
    return this.readRangeMainThread(range, lodLevel)
  }

  /** 读取视锥体内的点云（用于视锥剔除） */
  async readFrustum(frustum: THREE.Frustum, camera: THREE.Camera, lodLevel = 0): Promise<PointCloudChunk> {
    // 将视锥体转换为世界坐标系下的包围盒
    const range = this.frustumToRange(frustum, camera)
    return this.readRange(range, lodLevel)
  }

  /** 取消所有待处理请求 */
  cancelAll(): void {
    this.pendingRequests.forEach(({ reject }) => reject(new Error('Cancelled')))
    this.pendingRequests.clear()
    if (this.worker) {
      this.worker.postMessage({ type: 'cancelAll' })
    }
  }

  /** 解析文件头 */
  private async parseHeader(file: File): Promise<any> {
    // 读取前 1KB 解析 LAS/LAZ/COPC 头部
    const headerBuffer = await file.slice(0, 1024).arrayBuffer()
    const view = new DataView(headerBuffer)

    // LAS 1.4 头部结构
    const signature = String.fromCharCode(...new Uint8Array(headerBuffer, 0, 4))
    if (signature !== 'LASF') {
      throw new Error('Not a valid LAS/LAZ/COPC file')
    }

    return {
      signature,
      version: `${view.getUint8(24)}.${view.getUint8(25)}`,
      pointCount: view.getBigUint64(107, true),
      offset: view.getUint32(96, true),
      scale: [view.getFloat64(131, true), view.getFloat64(139, true), view.getFloat64(147, true)],
      offsetXYZ: [view.getFloat64(155, true), view.getFloat64(163, true), view.getFloat64(171, true)],
      bounds: {
        min: [view.getFloat64(179, true), view.getFloat64(187, true), view.getFloat64(195, true)],
        max: [view.getFloat64(203, true), view.getFloat64(211, true), view.getFloat64(219, true)],
      },
    }
  }

  /** 主线程读取实现（简化版，实际需解析 LAZ/COPC） */
  private async readRangeMainThread(range: PointCloudRange, lodLevel: number): Promise<PointCloudChunk> {
    if (!this.fileHandle) throw new Error('File not opened')

    await this.fileHandle.getFile()
    // 这里需要完整的 LAZ/COPC 解析器
    // 简化返回模拟数据
    const count = Math.min(this.options.maxPointsPerChunk, 10000)
    const positions = new Float32Array(count * 3)
    const colors = new Float32Array(count * 3)
    const intensities = new Float32Array(count)

    for (let i = 0; i < count; i++) {
      positions[i * 3] = range.min[0] + Math.random() * (range.max[0] - range.min[0])
      positions[i * 3 + 1] = range.min[1] + Math.random() * (range.max[1] - range.min[1])
      positions[i * 3 + 2] = range.min[2] + Math.random() * (range.max[2] - range.min[2])
      colors[i * 3] = Math.random()
      colors[i * 3 + 1] = Math.random()
      colors[i * 3 + 2] = Math.random()
      intensities[i] = Math.random() * 255
    }

    return {
      positions,
      colors,
      intensities,
      count,
      lodLevel,
      bounds: range,
    }
  }

  /** Worker 消息处理 */
  private onWorkerMessage(e: MessageEvent): void {
    const { id, type, data, error } = e.data
    const pending = this.pendingRequests.get(id)
    if (!pending) return

    this.pendingRequests.delete(id)

    if (type === 'readRange') {
      if (error) pending.reject(new Error(error))
      else pending.resolve(data)
    }
  }

  /** 视锥体转范围 */
  private frustumToRange(frustum: THREE.Frustum, camera: THREE.Camera): PointCloudRange {
    const projScreenMatrix = new THREE.Matrix4().multiplyMatrices(camera.projectionMatrix, camera.matrixWorldInverse)
    frustum.setFromProjectionMatrix(projScreenMatrix)

    // 简化：返回一个大范围
    return {
      min: [-1000, -1000, -100],
      max: [1000, 1000, 100],
    }
  }

  /** 清理资源 */
  dispose(): void {
    this.cancelAll()
    if (this.worker) {
      this.worker.terminate()
      this.worker = null
    }
    this.fileHandle = null
  }
}