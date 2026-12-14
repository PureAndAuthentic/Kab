import request from './client'
import type { components } from './types'

// ==================== 类型别名 ====================

type DatasetVersionCreateDTO = components['schemas']['DatasetVersionCreateDTO']
type DatasetVersionVO = components['schemas']['DatasetVersionVO']
type ModelVersionCreateDTO = components['schemas']['ModelVersionCreateDTO']
type ModelVersionVO = components['schemas']['ModelVersionVO']
type PromptVersionCreateDTO = components['schemas']['PromptVersionCreateDTO']
type PromptVersionVO = components['schemas']['PromptVersionVO']
type ExperimentCreateDTO = components['schemas']['ExperimentCreateDTO']
type ExperimentVO = components['schemas']['ExperimentVO']
type ExperimentMatrixVO = components['schemas']['ExperimentMatrixVO']
type VersionTraceVO = components['schemas']['VersionTraceVO']
type PageResultDatasetVersionVO = components['schemas']['PageResultDatasetVersionVO']
type PageResultModelVersionVO = components['schemas']['PageResultModelVersionVO']
type PageResultPromptVersionVO = components['schemas']['PageResultPromptVersionVO']
type PageResultExperimentVO = components['schemas']['PageResultExperimentVO']

// ==================== API 函数 ====================

/** 统一版本列表（五类合并） */
export async function listVersions(params?: {
  type?: string
  status?: string
  visibility?: string
}): Promise<components['schemas']['VersionVO'][]> {
  const res = await request.get('/versions', { params })
  return res.data
}

/** 数据集版本列表（游标分页） */
export async function listDatasetVersions(params?: {
  versionType?: 'A' | 'B'
  status?: string
  visibility?: string
  cursor?: number
  limit?: number
}): Promise<PageResultDatasetVersionVO> {
  const res = await request.get('/dataset-versions', { params: { ...params, versionType: params?.versionType ?? 'A', limit: params?.limit ?? 20 } })
  return res.data
}

/** 发布数据集版本 */
export async function createDatasetVersion(data: DatasetVersionCreateDTO): Promise<DatasetVersionVO> {
  const res = await request.post('/dataset-versions', data)
  return res.data
}

/** 数据集版本详情 */
export async function getDatasetVersion(id: number): Promise<DatasetVersionVO> {
  const res = await request.get(`/dataset-versions/${id}`)
  return res.data
}

/** 归档数据集版本 */
export async function archiveDatasetVersion(id: number, data?: { status?: string; visibility?: string }): Promise<void> {
  await request.patch(`/dataset-versions/${id}`, data)
}

/** 模型版本列表（游标分页） */
export async function listModelVersions(params?: {
  versionType?: 'C' | 'D'
  status?: string
  visibility?: string
  cursor?: number
  limit?: number
}): Promise<PageResultModelVersionVO> {
  const res = await request.get('/model-versions', { params: { ...params, versionType: params?.versionType ?? 'C', limit: params?.limit ?? 20 } })
  return res.data
}

/** 登记模型版本 */
export async function createModelVersion(data: ModelVersionCreateDTO): Promise<ModelVersionVO> {
  const res = await request.post('/model-versions', data)
  return res.data
}

/** 模型版本详情 */
export async function getModelVersion(id: number): Promise<ModelVersionVO> {
  const res = await request.get(`/model-versions/${id}`)
  return res.data
}

/** 归档模型版本 */
export async function archiveModelVersion(id: number, data?: { status?: string; visibility?: string }): Promise<void> {
  await request.patch(`/model-versions/${id}`, data)
}

/** 提示词版本列表（游标分页） */
export async function listPromptVersions(params?: {
  status?: string
  visibility?: string
  cursor?: number
  limit?: number
}): Promise<PageResultPromptVersionVO> {
  const res = await request.get('/prompt-versions', { params: { ...params, limit: params?.limit ?? 20 } })
  return res.data
}

/** 创建提示词版本 */
export async function createPromptVersion(data: PromptVersionCreateDTO): Promise<PromptVersionVO> {
  const res = await request.post('/prompt-versions', data)
  return res.data
}

/** 提示词版本详情 */
export async function getPromptVersion(id: number): Promise<PromptVersionVO> {
  const res = await request.get(`/prompt-versions/${id}`)
  return res.data
}

/** 归档提示词版本 */
export async function archivePromptVersion(id: number, data?: { status?: string; visibility?: string }): Promise<void> {
  await request.patch(`/prompt-versions/${id}`, data)
}

/** 创建实验矩阵（全排列） */
export async function createExperiments(data: ExperimentCreateDTO): Promise<{ experimentCount: number; group: string }> {
  const res = await request.post('/experiments', data)
  return res.data
}

/** 实验列表（游标分页） */
export async function listExperiments(params?: {
  ablationGroup?: string
  status?: string
  cursor?: number
  limit?: number
}): Promise<PageResultExperimentVO> {
  const res = await request.get('/experiments', { params: { ...params, limit: params?.limit ?? 20 } })
  return res.data
}

/** 实验详情 */
export async function getExperiment(id: number): Promise<ExperimentVO> {
  const res = await request.get(`/experiments/${id}`)
  return res.data
}

/** 矩阵对比 */
export async function getExperimentMatrix(params?: {
  ablationGroup?: string
  status?: string
}): Promise<ExperimentMatrixVO> {
  const res = await request.get('/experiments/matrix', { params })
  return res.data
}

/** 血缘追踪 */
export async function getVersionTrace(params: {
  type: 'DATASET' | 'MODEL' | 'PROMPT' | 'EXPERIMENT'
  id: number
  depth?: number
}): Promise<VersionTraceVO> {
  const res = await request.get('/versions/trace', { params })
  return res.data
}