<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage } from 'element-plus'
import { Upload, Search, DArrowRight, UploadFilled, Document, Close } from '@element-plus/icons-vue'

const fileInput = ref<HTMLInputElement | null>(null)

const cursorStore = useCursorStore()
const CURSOR_KEY = 'imports'

const searchQuery = ref('')
const loading = ref(false)
const uploadDialogVisible = ref(false)
const uploadFile = ref<File | null>(null)
const uploadProgress = ref(0)
const uploading = ref(false)

interface ImportTask {
  id: number
  name: string
  datasetName: string
  status: string
  totalCount: number
  successCount: number
  failedCount: number
  createdAt: string
}

const columns = [
  { prop: 'name', label: '任务名称', minWidth: '180' },
  { prop: 'datasetName', label: '目标数据集', width: '160' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'totalCount', label: '总数', width: '80' },
  { prop: 'successCount', label: '成功', width: '80' },
  { prop: 'failedCount', label: '失败', width: '80' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '160', fixed: 'right' as const },
]

async function fetchImports(append = false) {
  loading.value = true
  try {
    const mockData: ImportTask[] = [
      { id: 1, name: 'KITTI原始数据导入', datasetName: 'KITTI训练集', status: 'COMPLETED', totalCount: 7481, successCount: 7481, failedCount: 0, createdAt: '2024-01-20' },
      { id: 2, name: '激光雷达点云批量导入', datasetName: '自采集激光雷达数据', status: 'RUNNING', totalCount: 12000, successCount: 8500, failedCount: 12, createdAt: '2024-02-15' },
      { id: 3, name: '仿真数据导入', datasetName: '仿真场景数据集', status: 'PENDING', totalCount: 5000, successCount: 0, failedCount: 0, createdAt: '2024-03-05' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载导入任务失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { cursorStore.reset(CURSOR_KEY); fetchImports() }
function handleLoadMore() { fetchImports(true) }

function openUploadDialog() { uploadDialogVisible.value = true; uploadFile.value = null; uploadProgress.value = 0 }

function openFilePicker() {
  fileInput.value?.click()
}

function handleFileChange(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (file) uploadFile.value = file
}

async function handleUpload() {
  if (!uploadFile.value) { ElMessage.warning('请选择文件'); return }
  uploading.value = true
  try {
    // TODO: 调用预签名上传 API
    // const { uploadUrl } = await apiClient.post('/import/presign', { filename: uploadFile.value.name, contentType: uploadFile.value.type })
    // await axios.put(uploadUrl, uploadFile.value, { onUploadProgress: e => uploadProgress.value = Math.round((e.loaded / e.total) * 100) })
    // await apiClient.post('/import/tasks', { datasetId: 1, fileKey: ... })

    // 模拟上传进度
    for (let i = 0; i <= 100; i += 10) { uploadProgress.value = i; await new Promise(r => setTimeout(r, 100)) }
    ElMessage.success('上传成功，后台处理中')
    uploadDialogVisible.value = false
    cursorStore.reset(CURSOR_KEY)
    fetchImports()
  } catch (error) {
    ElMessage.error('上传失败')
  } finally {
    uploading.value = false
    uploadProgress.value = 0
  }
}

function handleRetry(_task: ImportTask) { ElMessage.info('重试任务（待实现）') }
function handleViewErrors(_task: ImportTask) { ElMessage.info('查看错误详情（待实现）') }

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = {
    COMPLETED: 'success', RUNNING: 'primary', PENDING: 'info', FAILED: 'danger', PARTIAL: 'warning',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = { COMPLETED: '完成', RUNNING: '运行中', PENDING: '等待中', FAILED: '失败', PARTIAL: '部分成功' }
  return map[status] || status
}

onMounted(() => { fetchImports() })
</script>

<template>
  <div class="import-view">
    <div class="page-header">
      <h1>数据导入</h1>
      <el-button type="primary" @click="openUploadDialog"><el-icon><Upload /></el-icon> 新建导入任务</el-button>
    </div>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="任务名称" clearable @keyup.enter="handleSearch" style="width: 300px" /></el-form-item>
        <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';handleSearch()">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <div v-if="!loading && cursorStore.items(CURSOR_KEY).length === 0" class="empty-state">
        <el-empty :image-size="120" description="暂无导入任务">
          <template #image>
            <el-icon class="empty-icon"><UploadFilled /></el-icon>
          </template>
          <template #default>
            <el-button type="primary" @click="openUploadDialog"><el-icon><Upload /></el-icon> 创建第一个导入任务</el-button>
          </template>
        </el-empty>
      </div>
      <el-table v-else :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'successCount'">
            <span :class="{ 'text-success': scope.row.successCount > 0 }">{{ scope.row.successCount }}</span>
          </template>
          <template #default="scope" v-if="col.prop === 'failedCount'">
            <span :class="{ 'text-danger': scope.row.failedCount > 0 }">{{ scope.row.failedCount }}</span>
          </template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link @click="handleRetry(scope.row)" v-if="scope.row.status === 'FAILED' || scope.row.status === 'PARTIAL'">重试</el-button>
            <el-divider direction="vertical" v-if="scope.row.status === 'FAILED' || scope.row.status === 'PARTIAL'" />
            <el-button size="small" link @click="handleViewErrors(scope.row)" v-if="scope.row.failedCount > 0">错误详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>

    <el-dialog v-model="uploadDialogVisible" title="新建导入任务" width="520px" destroy-on-close>
      <div class="upload-area" @click="openFilePicker()" :class="{ 'dragover': false }" @dragover.prevent @drop.prevent>
        <input type="file" ref="fileInput" style="display:none" @change="handleFileChange" accept=".zip,.tar,.pcd,.ply,.las,.jpg,.png,.json" />
        <div v-if="!uploadFile" class="upload-placeholder">
          <el-icon><UploadFilled /></el-icon>
          <p>点击或拖拽上传文件</p>
          <span>支持: ZIP, TAR, PCD, PLY, LAS, JPG, PNG, JSON</span>
        </div>
        <div v-else class="file-info">
          <el-icon><Document /></el-icon>
          <div>
            <p>{{ uploadFile.name }}</p>
            <span>{{ (uploadFile.size / 1024 / 1024).toFixed(2) }} MB</span>
          </div>
          <el-button size="small" @click="uploadFile = null"><el-icon><Close /></el-icon></el-button>
        </div>
      </div>

      <el-progress v-if="uploading" :percentage="uploadProgress" :stroke-width="16" status="success" />

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="uploadDialogVisible = false" :disabled="uploading">取消</el-button>
          <el-button type="primary" @click="handleUpload" :disabled="!uploadFile || uploading" :loading="uploading">上传并创建任务</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.import-view{height:100%}
.page-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:$kab-space-lg}h1{font-size:24px;font-weight:600;color:$kab-text-primary;margin:0}
.search-card{margin-bottom:$kab-space-md}
.upload-area{border:2px dashed $kab-border-color;border-radius:$kab-radius-md;padding:$kab-space-xl;text-align:center;cursor:pointer;transition:border-color $kab-transition-fast;
  &:hover{border-color:$kab-primary}
}
.upload-placeholder{display:flex;flex-direction:column;align-items:center;gap:$kab-space-sm;color:$kab-text-muted}.el-icon{font-size:32px;color:$kab-primary}span{font-size:12px}
.file-info{display:flex;align-items:center;justify-content:space-between;padding:$kab-space-md;background:$kab-bg-primary;border-radius:$kab-radius-sm}
.load-more{display:flex;align-items:center;justify-content:center;gap:$kab-space-sm;padding:$kab-space-md;color:$kab-text-muted;cursor:pointer
  &:hover{color:$kab-text-secondary}
}
.dialog-footer{display:flex;justify-content:flex-end;gap:$kab-space-sm}
.text-success{color:$kab-success}.text-danger{color:$kab-danger}

.empty-state {
  padding: $kab-space-xl;
  text-align: center;
}

.empty-icon {
  font-size: 48px;
  color: $kab-text-muted;
}
</style>