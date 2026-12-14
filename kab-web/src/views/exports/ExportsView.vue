<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage } from 'element-plus'
import { Plus, Search, DArrowRight, Download, Warning } from '@element-plus/icons-vue'

const exportForm = reactive({
  name: '',
  datasetId: '',
  format: 'COCO',
  split: 'train:val:test=8:1:1',
  fields: ['cuboid', 'bbox2d'],
})

const cursorStore = useCursorStore()
const CURSOR_KEY = 'exports'

const searchQuery = ref('')
const loading = ref(false)
const createDialogVisible = ref(false)
const creating = ref(false)

interface ExportTask {
  id: number
  name: string
  datasetName: string
  format: string
  split: string
  status: string
  progress: number
  fileSize: string
  downloadUrl: string | null
  createdAt: string
}

const columns = [
  { prop: 'name', label: '导出任务', minWidth: '180' },
  { prop: 'datasetName', label: '数据集', width: '140' },
  { prop: 'format', label: '格式', width: '100' },
  { prop: 'split', label: '划分', width: '120' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'progress', label: '进度', width: '160' },
  { prop: 'fileSize', label: '文件大小', width: '120' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '160', fixed: 'right' as const },
]

async function fetchExports(append = false) {
  loading.value = true
  try {
    const mockData: ExportTask[] = [
      { id: 1, name: 'KITTI完整导出', datasetName: 'KITTI训练集', format: 'COCO', split: 'train:val:test=8:1:1', status: 'COMPLETED', progress: 100, fileSize: '1.2 GB', downloadUrl: '#', createdAt: '2024-03-15 10:30' },
      { id: 2, name: 'YOLO格式导出', datasetName: '自采集图像数据', format: 'YOLOv8', split: 'train:val=9:1', status: 'RUNNING', progress: 65, fileSize: '-', downloadUrl: null, createdAt: '2024-03-16 14:20' },
      { id: 3, name: 'PointCloud分割导出', datasetName: '仿真场景数据集', format: 'KITTI', split: 'train:val:test=7:2:1', status: 'PENDING', progress: 0, fileSize: '-', downloadUrl: null, createdAt: '2024-03-17 09:00' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载导出任务失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { cursorStore.reset(CURSOR_KEY); fetchExports() }
function handleLoadMore() { fetchExports(true) }

function openCreateDialog() { createDialogVisible.value = true }

async function handleCreate() {
  creating.value = true
  try {
    // TODO: 调用创建导出 API
    await new Promise(r => setTimeout(r, 1000))
    ElMessage.success('导出任务已创建，后台处理中')
    createDialogVisible.value = false
    cursorStore.reset(CURSOR_KEY)
    fetchExports()
  } catch (error) {
    ElMessage.error('创建失败')
  } finally {
    creating.value = false
  }
}

function handleDownload(task: ExportTask) {
  if (task.downloadUrl) {
    window.open(task.downloadUrl)
  } else {
    ElMessage.warning('文件尚未生成')
  }
}

function handleRetry(_task: ExportTask) { ElMessage.info('重试任务（待实现）') }

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = { COMPLETED: 'success', RUNNING: 'primary', PENDING: 'info', FAILED: 'danger' }
  return map[status] || 'info'
}
function getStatusLabel(status: string) { const map: Record<string, string> = { COMPLETED: '完成', RUNNING: '运行中', PENDING: '等待中', FAILED: '失败' }; return map[status] || status }

onMounted(() => { fetchExports() })
</script>

<template>
  <div class="exports-view">
    <div class="page-header">
      <h1>导出管理</h1>
      <div style="display: flex; align-items: center; gap: 12px;">
        <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建导出</el-button>
        <el-tag effect="plain" type="warning" class="dev-badge">
          <el-icon><Warning /></el-icon>
          开发中
        </el-tag>
      </div>
    </div>

    <el-alert title="导出管理功能正在开发中，当前为演示界面" type="warning" show-icon :closable="false" class="dev-banner" />

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="任务名称" clearable @keyup.enter="handleSearch" style="width: 300px" /></el-form-item>
        <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';handleSearch()">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <el-table :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'progress'"><el-progress :percentage="scope.row.progress" :stroke-width="12" :show-text="true" /></template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="handleDownload(scope.row)" :disabled="!scope.row.downloadUrl"><el-icon><Download /></el-icon> 下载</el-button>
            <el-divider direction="vertical" v-if="scope.row.status === 'FAILED'" />
            <el-button size="small" link @click="handleRetry(scope.row)" v-if="scope.row.status === 'FAILED'">重试</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>

    <el-dialog v-model="createDialogVisible" title="新建导出任务" width="560px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="任务名称" required><el-input v-model="exportForm.name" placeholder="请输入任务名称" /></el-form-item>
        <el-form-item label="数据集" required><el-select v-model="exportForm.datasetId" placeholder="请选择数据集" style="width: 100%"><el-option label="KITTI训练集" value="1" /><el-option label="自采集激光雷达数据" value="2" /><el-option label="仿真场景数据集" value="3" /></el-select></el-form-item>
        <el-form-item label="导出格式" required><el-select v-model="exportForm.format" placeholder="请选择格式" style="width: 100%"><el-option label="COCO" value="COCO" /><el-option label="YOLOv8" value="YOLOv8" /><el-option label="KITTI" value="KITTI" /><el-option label="Pascal VOC" value="VOC" /><el-option label="TFRecord" value="TFRecord" /></el-select></el-form-item>
        <el-form-item label="数据划分" required><el-input v-model="exportForm.split" placeholder="如 train:val:test=8:1:1" /></el-form-item>
        <el-form-item label="包含字段"><el-checkbox-group v-model="exportForm.fields"><el-checkbox label="3D框" name="cuboid" /><el-checkbox label="2D框" name="bbox2d" /><el-checkbox label="分割" name="segmentation" /><el-checkbox label="关键点" name="keypoints" /><el-checkbox label="属性" name="attributes" /></el-checkbox-group></el-form-item>
      </el-form>
      <template #footer><div class="dialog-footer"><el-button @click="createDialogVisible=false">取消</el-button><el-button type="primary" @click="handleCreate" :loading="creating">创建任务</el-button></div></template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.exports-view{height:100%}
.page-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:$kab-space-lg}h1{font-size:24px;font-weight:600;color:$kab-text-primary;margin:0}
.search-card{margin-bottom:$kab-space-md}
.load-more{display:flex;align-items:center;justify-content:center;gap:$kab-space-sm;padding:$kab-space-md;color:$kab-text-muted;cursor:pointer
  &:hover{color:$kab-text-secondary}
}
.dialog-footer{display:flex;justify-content:flex-end;gap:$kab-space-sm}

.dev-badge {
  margin-left: $kab-space-md;
  font-size: 12px;
  height: 24px;
  line-height: 20px;
}

.dev-banner {
  margin-bottom: $kab-space-md;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: $kab-space-lg;
}

h1 {
  font-size: 24px;
  font-weight: 600;
  color: $kab-text-primary;
  margin: 0;
}
</style>