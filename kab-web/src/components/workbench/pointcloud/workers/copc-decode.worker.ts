/**
 * COPC 解码 Worker
 * 设计依据：02.整体架构设计.md 决策 17 (COPC/LAZ 分块流式)
 * 在 Web Worker 中解析 LAZ/COPC 文件，避免阻塞主线程
 */

// 类型定义
interface WorkerMessage {
  type: 'init' | 'readRange' | 'cancelAll'
  id?: number
  fileHandle?: FileSystemFileHandle
  header?: any
  range?: { min: number[]; max: number[] }
  lodLevel?: number
}

interface WorkerResponse {
  id: number
  type: 'readRange'
  data?: {
    positions: Float32Array
    colors?: Float32Array
    intensities?: Float32Array
    count: number
    lodLevel: number
    bounds: { min: number[]; max: number[] }
  }
  error?: string
}

// LAZ 解码器（简化版，实际应使用 laz-perf 或类似库）
class LazDecoder {
  decode(): { positions: Float32Array; colors?: Float32Array; intensities?: Float32Array } {
    // 简化实现：实际需要完整的 LAS/LAZ 解析
    // 这里返回模拟数据
    const pointCount = 10000
    const positions = new Float32Array(pointCount * 3)
    const colors = new Float32Array(pointCount * 3)
    const intensities = new Float32Array(pointCount)

    for (let i = 0; i < pointCount; i++) {
      positions[i * 3] = (Math.random() - 0.5) * 2000
      positions[i * 3 + 1] = (Math.random() - 0.5) * 2000
      positions[i * 3 + 2] = Math.random() * 100
      colors[i * 3] = Math.random()
      colors[i * 3 + 1] = Math.random()
      colors[i * 3 + 2] = Math.random()
      intensities[i] = Math.random() * 255
    }

    return { positions, colors, intensities }
  }
}

// COPC 索引解析器
class CopcIndex {
  parse(): any {
    // 解析 COPC VLR (Variable Length Records)
    // 查找 COPC 信息 VLR
    return { rootOffset: 0, rootSize: 0, depth: 8 }
  }
}

// Worker 状态
let fileBuffer: ArrayBuffer | null = null
let copcIndex: CopcIndex | null = null
const pendingRequests = new Map<number, (data: any) => void>()

// 主消息处理
self.onmessage = async (e: MessageEvent<WorkerMessage>) => {
  const { type, id, fileHandle: handle, header, range, lodLevel } = e.data

  switch (type) {
    case 'init':
      await handleInit(handle!, header)
      break
    case 'readRange':
      if (id !== undefined) await handleReadRange(id, range!, lodLevel!)
      break
    case 'cancelAll':
      handleCancelAll()
      break
  }
}

async function handleInit(handle: FileSystemFileHandle, _header: any): Promise<void> {
  const file = await handle.getFile()
  fileBuffer = await file.arrayBuffer()

  // 解析 COPC 索引
  copcIndex = new CopcIndex()
  const indexInfo = copcIndex.parse()
  console.log('[Worker] COPC index parsed:', indexInfo)

  // 通知主线程初始化完成
  self.postMessage({ type: 'initComplete', indexInfo })
}

async function handleReadRange(id: number, range: { min: number[]; max: number[] }, lodLevel: number): Promise<void> {
  if (!fileBuffer) {
    postError(id, 'File not initialized')
    return
  }

  try {
    // 这里应该根据 range 和 lodLevel 从文件中读取对应的点云数据
    // 简化：使用解码器解析整个文件（实际应按范围读取）
    const decoder = new LazDecoder()
    const { positions, colors, intensities } = decoder.decode()

    // 过滤范围内的点
    const filtered = filterPointsByRange(positions, colors, intensities, range)

    const response: WorkerResponse = {
      id,
      type: 'readRange',
      data: {
        positions: filtered.positions,
        colors: filtered.colors,
        intensities: filtered.intensities,
        count: filtered.count,
        lodLevel,
        bounds: range,
      },
    }

    const transfer: Transferable[] = [filtered.positions.buffer]
    if (filtered.colors) transfer.push(filtered.colors.buffer)
    if (filtered.intensities) transfer.push(filtered.intensities.buffer)
    ;(self as unknown as Worker).postMessage(response, transfer)
  } catch (err) {
    postError(id, err instanceof Error ? err.message : 'Unknown error')
  }
}

function filterPointsByRange(
  positions: Float32Array,
  colors: Float32Array | undefined,
  intensities: Float32Array | undefined,
  range: { min: number[]; max: number[] }
): { positions: Float32Array; colors?: Float32Array; intensities?: Float32Array; count: number } {
  const [minX, minY, minZ] = range.min
  const [maxX, maxY, maxZ] = range.max

  const indices: number[] = []
  for (let i = 0; i < positions.length / 3; i++) {
    const x = positions[i * 3]
    const y = positions[i * 3 + 1]
    const z = positions[i * 3 + 2]
    if (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ) {
      indices.push(i)
    }
  }

  const count = indices.length
  const outPositions = new Float32Array(count * 3)
  const outColors = colors ? new Float32Array(count * 3) : undefined
  const outIntensities = intensities ? new Float32Array(count) : undefined

  indices.forEach((idx, i) => {
    outPositions[i * 3] = positions[idx * 3]
    outPositions[i * 3 + 1] = positions[idx * 3 + 1]
    outPositions[i * 3 + 2] = positions[idx * 3 + 2]
    if (outColors) {
      outColors[i * 3] = colors![idx * 3]
      outColors[i * 3 + 1] = colors![idx * 3 + 1]
      outColors[i * 3 + 2] = colors![idx * 3 + 2]
    }
    if (outIntensities) {
      outIntensities[i] = intensities![idx]
    }
  })

  return { positions: outPositions, colors: outColors, intensities: outIntensities, count }
}

function handleCancelAll(): void {
  pendingRequests.clear()
}

function postError(id: number, error: string): void {
  self.postMessage({ id, type: 'readRange', error })
}

// 导出类型供主线程使用
export type { WorkerMessage, WorkerResponse }