<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, DArrowRight, Files } from '@element-plus/icons-vue'

const cursorStore = useCursorStore()
const CURSOR_KEY = 'datasets'

const searchQuery = ref('')
const loading = ref(false)
const dialogVisible = ref(false)
const editingDataset = ref<Dataset | null>(null)

interface Dataset {
  id: number
  name: string
  templateName: string
  status: string
  totalFrames: number
  annotatedFrames: number
  splitRatio: string
  createdAt: string
}

const columns = [
  { prop: 'name', label: '数据集名称', minWidth: '180' },
  { prop: 'templateName', label: '关联模板', width: '140' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'totalFrames', label: '总帧数', width: '100' },
  { prop: 'annotatedFrames', label: '已标注', width: '100' },
  { prop: 'splitRatio', label: '划分比例', width: '140' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '240', fixed: 'right' as const },
]

async function fetchDatasets(append = false) {
  loading.value = true
  try {
    const mockData: Dataset[] = [
      { id: 1, name: 'KITTI训练集', templateName: '点云3D检测框', status: 'READY', totalFrames: 7481, annotatedFrames: 7481, splitRatio: '8:1:1', createdAt: '2024-01-20' },
      { id: 2, name: '自采集激光雷达数据', templateName: '点云3D检测框', status: 'SPLIT', totalFrames: 12000, annotatedFrames: 8500, splitRatio: '7:2:1', createdAt: '2024-02-10' },
      { id: 3, name: '仿真场景数据集', templateName: '语义分割', status: 'IMPORTING', totalFrames: 5000, annotatedFrames: 0, splitRatio: '未划分', createdAt: '2024-03-05' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载数据集列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  cursorStore.reset(CURSOR_KEY)
  fetchDatasets()
}

function handleLoadMore() {
  fetchDatasets(true)
}

function openCreateDialog() {
  editingDataset.value = null
  dialogVisible.value = true
}

function handleSave() {
  ElMessage.success(editingDataset.value ? '更新成功' : '创建成功')
  dialogVisible.value = false
  cursorStore.reset(CURSOR_KEY)
  fetchDatasets()
}

function handleDelete(dataset: Dataset) {
  ElMessageBox.confirm(`确定要删除数据集「${dataset.name}」吗？`, '提示', {
    confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
  }).then(() => { ElMessage.success('删除成功'); cursorStore.reset(CURSOR_KEY); fetchDatasets() }).catch(() => {})
}

function handleSplit(_dataset: Dataset) {
  ElMessage.info('跳转到划分页面（待实现）')
}

function handleImport(_dataset: Dataset) {
  ElMessage.info('跳转到导入页面（待实现）')
}

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger'> = {
    READY: 'success', SPLIT: 'success', IMPORTING: 'warning',
    SPLITTING: 'warning', DRAFT: 'info', ARCHIVED: 'info',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    READY: '就绪', SPLIT: '已划分', IMPORTING: '导入中',
    SPLITTING: '划分中', DRAFT: '草稿', ARCHIVED: '已归档',
  }
  return map[status] || status
}

function getProgress(dataset: Dataset) {
  return dataset.totalFrames > 0 ? Math.round((dataset.annotatedFrames / dataset.totalFrames) * 100) : 0
}

onMounted(() => { fetchDatasets() })
</script>

<template>
  <div class="datasets-view">
    <div class="page-header">
      <h1>数据集管理</h1>
      <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建数据集</el-button>
    </div>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="数据集名称" clearable @keyup.enter="handleSearch" style="width: 300px" /></el-form-item>
        <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';handleSearch()">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <div v-if="!loading && cursorStore.items(CURSOR_KEY).length === 0" class="empty-state">
        <el-empty :image-size="120" description="暂无数据集">
          <template #image>
            <el-icon class="empty-icon"><Files /></el-icon>
          </template>
          <template #default>
            <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 创建第一个数据集</el-button>
          </template>
        </el-empty>
      </div>
      <el-table v-else :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'annotatedFrames'">
            <div class="progress-cell">
              <span>{{ scope.row.annotatedFrames }} / {{ scope.row.totalFrames }}</span>
              <el-progress :percentage="getProgress(scope.row)" :stroke-width="12" :show-text="false" style="width: 100px; margin-top: 4px" />
            </div>
          </template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="handleImport(scope.row)">导入</el-button><el-divider direction="vertical" />
            <el-button size="small" link @click="handleSplit(scope.row)">划分</el-button><el-divider direction="vertical" />
            <el-button size="small" link :danger="true" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingDataset ? '编辑数据集' : '新建数据集'" width="560px" destroy-on-close>
      <el-form :model="editingDataset || {}" label-width="100px">
        <el-form-item label="数据集名称" required><el-input v-model="editingDataset!.name" placeholder="请输入名称" /></el-form-item>
        <el-form-item label="关联模板" required><el-select v-model="editingDataset!.templateName" placeholder="请选择模板" style="width: 100%"><el-option label="点云3D检测框" value="点云3D检测框" /><el-option label="2D目标检测" value="2D目标检测" /><el-option label="语义分割" value="语义分割" /></el-select></el-form-item>
        <el-form-item label="划分比例"><el-input v-model="editingDataset!.splitRatio" placeholder="如 8:1:1" /></el-form-item>
        <el-form-item label="状态"><el-select v-model="editingDataset!.status" placeholder="请选择" style="width: 100%"><el-option label="草稿" value="DRAFT" /><el-option label="就绪" value="READY" /><el-option label="已归档" value="ARCHIVED" /></el-select></el-form-item>
      </el-form>
      <template #footer><div class="dialog-footer"><el-button @click="dialogVisible=false">取消</el-button><el-button type="primary" @click="handleSave" :loading="loading">{{ editingDataset ? '保存' : '创建' }}</el-button></div></template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.datasets-view{height:100%}
.page-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:$kab-space-lg}h1{font-size:24px;font-weight:600;color:$kab-text-primary;margin:0}
.search-card{margin-bottom:$kab-space-md}
.progress-cell{display:flex;flex-direction:column;gap:4px}
.load-more{display:flex;align-items:center;justify-content:center;gap:$kab-space-sm;padding:$kab-space-md;color:$kab-text-muted;cursor:pointer
  &:hover{color:$kab-text-secondary}
}
.dialog-footer{display:flex;justify-content:flex-end;gap:$kab-space-sm}

.empty-state {
  padding: $kab-space-xl;
  text-align: center;
}

.empty-icon {
  font-size: 48px;
  color: $kab-text-muted;
}
</style>