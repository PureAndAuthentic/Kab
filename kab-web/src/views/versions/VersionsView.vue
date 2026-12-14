<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage, ElMessageBox } from 'element-plus'
import { DArrowRight, Plus, Files, Monitor } from '@element-plus/icons-vue'
import {
  listDatasetVersions,
  createDatasetVersion,
  listModelVersions,
  createModelVersion,
  listPromptVersions,
  createPromptVersion,
  archiveDatasetVersion,
  archiveModelVersion,
  archivePromptVersion,
} from '@/api/version'
import type { components } from '@/api/types'

type DatasetVersionVO = components['schemas']['DatasetVersionVO']
type ModelVersionVO = components['schemas']['ModelVersionVO']
type PromptVersionVO = components['schemas']['PromptVersionVO']

const cursorStore = useCursorStore()
const CURSOR_KEY = 'dataset-versions'

// 当前标签页：'dataset' | 'model' | 'prompt'
const activeTab = ref<'dataset' | 'model' | 'prompt'>('dataset')
const loading = ref(false)
const createDialogVisible = ref(false)
const creating = ref(false)

// 创建表单
const datasetForm = reactive({
  versionType: 'A' as 'A' | 'B',
  name: '',
  datasetId: 1,
  templateVersionId: 1,
  calibrationId: 1,
  splitId: 1,
  episodeCount: 0,
  frameCount: 0,
  sceneCount: 0,
  visibility: 'PRIVATE' as 'PRIVATE' | 'PROJECT_SHARED' | 'PUBLIC',
})

const modelForm = reactive({
  versionType: 'C' as 'C' | 'D',
  name: '',
  framework: 'PyTorch',
  weightsPath: '',
  sha256: '',
  hyperparams: '{}',
  sourceDatasetVersionId: undefined as number | undefined,
  trainingJobRef: '',
  visibility: 'PROJECT_SHARED' as 'PRIVATE' | 'PROJECT_SHARED' | 'PUBLIC',
})

const promptForm = reactive({
  name: '',
  content: '',
  visibility: 'PRIVATE' as 'PRIVATE' | 'PROJECT_SHARED' | 'PUBLIC',
})

// 表格列定义
const datasetColumns = [
  { prop: 'versionNo', label: '版本号', width: '140' },
  { prop: 'versionType', label: '类型', width: '100' },
  { prop: 'name', label: '名称', minWidth: '160' },
  { prop: 'datasetId', label: '数据集ID', width: '100' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'visibility', label: '可见性', width: '120' },
  { prop: 'episodeCount', label: 'Episode数', width: '100' },
  { prop: 'frameCount', label: '帧数', width: '100' },
  { prop: 'sceneCount', label: '场景数', width: '100' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '160', fixed: 'right' as const },
]

const modelColumns = [
  { prop: 'versionNo', label: '版本号', width: '140' },
  { prop: 'versionType', label: '类型', width: '100' },
  { prop: 'name', label: '名称', minWidth: '160' },
  { prop: 'framework', label: '框架', width: '120' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'visibility', label: '可见性', width: '120' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '160', fixed: 'right' as const },
]

const promptColumns = [
  { prop: 'versionNo', label: '版本号', width: '140' },
  { prop: 'name', label: '名称', minWidth: '160' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'visibility', label: '可见性', width: '120' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '160', fixed: 'right' as const },
]

// 获取当前列表的 columns
const currentColumns = computed(() => {
  switch (activeTab.value) {
    case 'dataset': return datasetColumns
    case 'model': return modelColumns
    case 'prompt': return promptColumns
  }
})

// 获取当前列表数据
const currentItems = computed(() => {
  switch (activeTab.value) {
    case 'dataset': return cursorStore.items<DatasetVersionVO>(CURSOR_KEY)
    case 'model': return cursorStore.items<ModelVersionVO>('model-versions')
    case 'prompt': return cursorStore.items<PromptVersionVO>('prompt-versions')
  }
})

const currentHasMore = computed(() => {
  switch (activeTab.value) {
    case 'dataset': return cursorStore.hasMore(CURSOR_KEY)
    case 'model': return cursorStore.hasMore('model-versions')
    case 'prompt': return cursorStore.hasMore('prompt-versions')
  }
})

async function fetchList(append = false) {
  loading.value = true
  try {
    switch (activeTab.value) {
      case 'dataset': {
        const res = await listDatasetVersions({ limit: 20 })
        cursorStore.setData(CURSOR_KEY, res.items || [], res.nextCursor, res.hasMore, append)
        break
      }
      case 'model': {
        const res = await listModelVersions({ limit: 20 })
        cursorStore.setData('model-versions', res.items || [], res.nextCursor, res.hasMore, append)
        break
      }
      case 'prompt': {
        const res = await listPromptVersions({ limit: 20 })
        cursorStore.setData('prompt-versions', res.items || [], res.nextCursor, res.hasMore, append)
        break
      }
    }
  } catch (error) {
    ElMessage.error('加载版本列表失败')
    console.error(error)
  } finally {
    loading.value = false
  }
}

function handleTabChange(_pane: any, _ev: any, name?: string) {
  const tab = (name || activeTab.value) as 'dataset' | 'model' | 'prompt'
  activeTab.value = tab
  cursorStore.reset(tab === 'dataset' ? CURSOR_KEY : tab === 'model' ? 'model-versions' : 'prompt-versions')
  fetchList()
}

function handleLoadMore() {
  fetchList(true)
}

function openCreateDialog() {
  createDialogVisible.value = true
}

async function handleCreate() {
  creating.value = true
  try {
    switch (activeTab.value) {
      case 'dataset':
        await createDatasetVersion(datasetForm as any)
        break
      case 'model':
        await createModelVersion(modelForm as any)
        break
      case 'prompt':
        await createPromptVersion(promptForm as any)
        break
    }
    ElMessage.success('创建成功')
    createDialogVisible.value = false
    // 重置表单
    if (activeTab.value === 'dataset') {
      Object.assign(datasetForm, { name: '', datasetId: 1, templateVersionId: 1, calibrationId: 1, splitId: 1 })
    } else if (activeTab.value === 'model') {
      Object.assign(modelForm, { name: '', framework: 'PyTorch', weightsPath: '', sha256: '', hyperparams: '{}' })
    } else {
      Object.assign(promptForm, { name: '', content: '' })
    }
    cursorStore.reset(activeTab.value === 'dataset' ? CURSOR_KEY : activeTab.value === 'model' ? 'model-versions' : 'prompt-versions')
    fetchList()
  } catch (error) {
    ElMessage.error('创建失败')
    console.error(error)
  } finally {
    creating.value = false
  }
}

function handleArchive(row: any) {
  ElMessageBox.confirm(`确定归档版本 ${row.versionNo}？`, '确认归档', {
    confirmButtonText: '归档',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(async () => {
    try {
      if (activeTab.value === 'dataset') await archiveDatasetVersion(row.id, { status: 'ARCHIVED' })
      else if (activeTab.value === 'model') await archiveModelVersion(row.id, { status: 'ARCHIVED' })
      else await archivePromptVersion(row.id, { status: 'ARCHIVED' })
      ElMessage.success('归档成功')
      fetchList()
    } catch (error) {
      ElMessage.error('归档失败')
    }
  }).catch(() => {})
}

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger'> = {
    ACTIVE: 'success',
    PUBLISHED: 'success',
    DRAFT: 'warning',
    ARCHIVED: 'info',
    DEPRECATED: 'danger',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    ACTIVE: '激活',
    PUBLISHED: '已发布',
    DRAFT: '草稿',
    ARCHIVED: '已归档',
    DEPRECATED: '已废弃',
  }
  return map[status] || status
}

function getTypeLabel(type: string) {
  const map: Record<string, string> = {
    A: 'A-导入快照',
    B: 'B-标注切片',
    C: 'C-外部制品',
    D: 'D-内部训练',
    E: 'E-提示词',
  }
  return map[type] || type
}

onMounted(() => { fetchList() })
</script>

<template>
  <div class="versions-view">
    <div class="page-header">
      <h1>版本管理</h1>
      <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建版本</el-button>
    </div>

    <el-tabs v-model="activeTab" @tab-click="handleTabChange" class="version-tabs">
      <el-tab-pane label="数据集版本 (A/B)" name="dataset"><el-icon><Files /></el-icon></el-tab-pane>
      <el-tab-pane label="模型版本 (C/D)" name="model"><el-icon><Monitor /></el-icon></el-tab-pane>
      <el-tab-pane label="提示词版本 (E)" name="prompt"><el-icon><Files /></el-icon></el-tab-pane>
    </el-tabs>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item>
          <el-button @click="cursorStore.reset(activeTab === 'dataset' ? CURSOR_KEY : activeTab === 'model' ? 'model-versions' : 'prompt-versions'); fetchList()">刷新</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <el-table
        :data="currentItems"
        :loading="loading"
        border
        stripe
        @scroll="handleLoadMore"
      >
        <el-table-column v-for="col in currentColumns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="_scope" v-if="col.prop === 'status'">
            <el-tag :type="getStatusTagType(_scope.row.status)" effect="plain">{{ getStatusLabel(_scope.row.status) }}</el-tag>
          </template>
          <template #default="_scope" v-if="col.prop === 'versionType'">
            <el-tag effect="plain">{{ getTypeLabel(_scope.row.versionType) }}</el-tag>
          </template>
          <template #default="_scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="handleArchive(_scope.row)" :disabled="_scope.row.status === 'ARCHIVED'">归档</el-button>
            <el-divider direction="vertical" />
            <el-button size="small" link @click="ElMessage.info('详情待实现')">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="currentHasMore" class="load-more" @click="handleLoadMore">
        <el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button>
        <span>加载更多</span>
      </div>
    </el-card>

    <!-- 创建版本弹窗 -->
    <el-dialog v-model="createDialogVisible" :title="activeTab === 'dataset' ? '发布数据集版本' : activeTab === 'model' ? '登记模型版本' : '创建提示词版本'" width="600px" destroy-on-close>
      <el-form label-width="130px" v-if="activeTab === 'dataset'">
        <el-form-item label="版本类型" required>
          <el-select v-model="datasetForm.versionType" placeholder="请选择" style="width: 100%">
            <el-option label="A-导入快照" value="A" />
            <el-option label="B-标注切片" value="B" />
          </el-select>
        </el-form-item>
        <el-form-item label="版本名称" required><el-input v-model="datasetForm.name" placeholder="如：v1.0 导入快照" /></el-form-item>
        <el-form-item label="数据集 ID" required><el-input-number v-model="datasetForm.datasetId" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="模板版本 ID" required><el-input-number v-model="datasetForm.templateVersionId" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="标定 ID"><el-input-number v-model="datasetForm.calibrationId" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="切分 ID"><el-input-number v-model="datasetForm.splitId" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="Episode 数"><el-input-number v-model="datasetForm.episodeCount" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="帧数"><el-input-number v-model="datasetForm.frameCount" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="场景数"><el-input-number v-model="datasetForm.sceneCount" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="可见性">
          <el-select v-model="datasetForm.visibility" placeholder="请选择" style="width: 100%">
            <el-option label="私有" value="PRIVATE" />
            <el-option label="项目共享" value="PROJECT_SHARED" />
            <el-option label="公开" value="PUBLIC" />
          </el-select>
        </el-form-item>
      </el-form>

      <el-form label-width="130px" v-if="activeTab === 'model'">
        <el-form-item label="版本类型" required>
          <el-select v-model="modelForm.versionType" placeholder="请选择" style="width: 100%">
            <el-option label="C-外部制品" value="C" />
            <el-option label="D-内部训练" value="D" />
          </el-select>
        </el-form-item>
        <el-form-item label="版本名称" required><el-input v-model="modelForm.name" placeholder="如：YOLOv8 模型" /></el-form-item>
        <el-form-item label="框架"><el-input v-model="modelForm.framework" placeholder="PyTorch 2.1" /></el-form-item>
        <el-form-item label="权重路径"><el-input v-model="modelForm.weightsPath" placeholder="s3://kab-models/xxx.pth" /></el-form-item>
        <el-form-item label="SHA256"><el-input v-model="modelForm.sha256" placeholder="64位十六进制" /></el-form-item>
        <el-form-item label="超参 JSON"><el-input v-model="modelForm.hyperparams" type="textarea" :rows="3" placeholder='{"lr":0.001,"batch_size":32}' /></el-form-item>
        <el-form-item label="源数据集版本 ID"><el-input-number v-model="modelForm.sourceDatasetVersionId" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="训练任务引用"><el-input v-model="modelForm.trainingJobRef" placeholder="可选" /></el-form-item>
        <el-form-item label="可见性">
          <el-select v-model="modelForm.visibility" placeholder="请选择" style="width: 100%">
            <el-option label="私有" value="PRIVATE" />
            <el-option label="项目共享" value="PROJECT_SHARED" />
            <el-option label="公开" value="PUBLIC" />
          </el-select>
        </el-form-item>
      </el-form>

      <el-form label-width="130px" v-if="activeTab === 'prompt'">
        <el-form-item label="版本名称" required><el-input v-model="promptForm.name" placeholder="如：默认提示词 v1" /></el-form-item>
        <el-form-item label="内容" required><el-input v-model="promptForm.content" type="textarea" :rows="5" placeholder="提示词内容" /></el-form-item>
        <el-form-item label="可见性">
          <el-select v-model="promptForm.visibility" placeholder="请选择" style="width: 100%">
            <el-option label="私有" value="PRIVATE" />
            <el-option label="项目共享" value="PROJECT_SHARED" />
            <el-option label="公开" value="PUBLIC" />
          </el-select>
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="createDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleCreate" :loading="creating">创建</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.versions-view { height: 100% }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: $kab-space-lg }
.page-header h1 { font-size: 24px; font-weight: 600; color: $kab-text-primary; margin: 0 }
.version-tabs { margin-bottom: $kab-space-md }
.search-card { margin-bottom: $kab-space-md }
.dialog-footer { display: flex; justify-content: flex-end; gap: $kab-space-sm }
.load-more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: $kab-space-sm;
  padding: $kab-space-md;
  color: $kab-text-muted;
  cursor: pointer;
  &:hover { color: $kab-text-secondary; }
}
</style>