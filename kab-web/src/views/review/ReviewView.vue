<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, DArrowRight, Warning } from '@element-plus/icons-vue'

const mockFrameReviews = [
  { frame: 1, result: 'PASS', issues: '-', reviewer: '审核员1', reviewedAt: '2024-03-15 11:00' },
  { frame: 2, result: 'FAIL', issues: '漏标行人', reviewer: '审核员1', reviewedAt: '2024-03-15 11:05' },
  { frame: 3, result: 'PASS', issues: '-', reviewer: '审核员1', reviewedAt: '2024-03-15 11:10' },
]

const cursorStore = useCursorStore()
const CURSOR_KEY = 'reviews'

const searchQuery = ref('')
const statusFilter = ref('')
const loading = ref(false)
const detailDialogVisible = ref(false)
const currentReview = ref<ReviewTask | null>(null)

interface ReviewTask {
  id: number
  taskName: string
  datasetName: string
  submitter: string
  submittedAt: string
  status: string
  progress: number
  framesTotal: number
  framesReviewed: number
}

const columns = [
  { prop: 'taskName', label: '任务名称', minWidth: '180' },
  { prop: 'datasetName', label: '数据集', width: '140' },
  { prop: 'submitter', label: '提交人', width: '120' },
  { prop: 'submittedAt', label: '提交时间', width: '180' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'progress', label: '复核进度', width: '160' },
  { prop: 'actions', label: '操作', width: '180', fixed: 'right' as const },
]

async function fetchReviews(append = false) {
  loading.value = true
  try {
    const mockData: ReviewTask[] = [
      { id: 1, taskName: '点云3D检测标注-批次1', datasetName: 'KITTI训练集', submitter: '张三', submittedAt: '2024-03-15 10:30', status: 'REVIEWING', progress: 45, framesTotal: 100, framesReviewed: 45 },
      { id: 2, taskName: '2D检测框标注-批次1', datasetName: '自采集图像数据', submitter: '李四', submittedAt: '2024-03-16 14:20', status: 'PENDING', progress: 0, framesTotal: 200, framesReviewed: 0 },
      { id: 3, taskName: '语义分割标注-批次1', datasetName: '仿真场景数据集', submitter: '王五', submittedAt: '2024-03-17 09:00', status: 'APPROVED', progress: 100, framesTotal: 50, framesReviewed: 50 },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载复核任务失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { cursorStore.reset(CURSOR_KEY); fetchReviews() }
function handleLoadMore() { fetchReviews(true) }

function openDetail(task: ReviewTask) {
  currentReview.value = task
  detailDialogVisible.value = true
}

function handleApprove(task: ReviewTask) {
  ElMessageBox.confirm(`确定通过任务「${task.taskName}」的复核吗？`, '确认通过', {
    confirmButtonText: '通过', cancelButtonText: '取消', type: 'warning',
  }).then(() => { ElMessage.success('复核通过'); fetchReviews() }).catch(() => {})
}

function handleReject(_task: ReviewTask) {
  ElMessageBox.prompt('请输入驳回理由', '驳回任务', {
    confirmButtonText: '驳回', cancelButtonText: '取消', inputPlaceholder: '驳回理由',
  }).then((result) => {
    const value = (result as { value: string }).value
    ElMessage.success('已驳回: ' + value)
    fetchReviews()
  }).catch(() => {})
}

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = {
    APPROVED: 'success', REJECTED: 'danger', REVIEWING: 'primary', PENDING: 'info',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = { APPROVED: '已通过', REJECTED: '已驳回', REVIEWING: '复核中', PENDING: '待复核' }
  return map[status] || status
}

onMounted(() => { fetchReviews() })
</script>

<template>
  <div class="review-view">
    <div class="page-header">
      <h1>审核中心</h1>
      <el-tag effect="plain" type="warning" class="dev-badge">
        <el-icon><Warning /></el-icon>
        开发中
      </el-tag>
    </div>

    <el-alert title="审核中心功能正在开发中，当前为演示界面" type="warning" show-icon :closable="false" class="dev-banner" />

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="任务名称/提交人" clearable @keyup.enter="handleSearch" style="width: 250px" /></el-form-item>
        <el-form-item label="状态"><el-select v-model="statusFilter" placeholder="全部状态" style="width: 150px" clearable><el-option label="待复核" value="PENDING" /><el-option label="复核中" value="REVIEWING" /><el-option label="已通过" value="APPROVED" /><el-option label="已驳回" value="REJECTED" /></el-select></el-form-item>
        <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';statusFilter='';handleSearch()">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <el-table :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'progress'"><el-progress :percentage="scope.row.progress" :stroke-width="12" :show-text="true" /></template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="openDetail(scope.row)">详情</el-button>
            <el-divider direction="vertical" />
            <el-button size="small" link :type="scope.row.status === 'REVIEWING' ? 'success' : ''" @click="handleApprove(scope.row)" :disabled="scope.row.status !== 'REVIEWING'">通过</el-button>
            <el-divider direction="vertical" v-if="scope.row.status === 'REVIEWING'" />
            <el-button size="small" link :danger="true" @click="handleReject(scope.row)" :disabled="scope.row.status !== 'REVIEWING'">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>

    <el-dialog v-model="detailDialogVisible" title="复核详情" width="800px" destroy-on-close>
      <div v-if="currentReview" class="detail-content">
        <el-descriptions border :column="2" size="small">
          <el-descriptions-item label="任务名称">{{ currentReview.taskName }}</el-descriptions-item>
          <el-descriptions-item label="数据集">{{ currentReview.datasetName }}</el-descriptions-item>
          <el-descriptions-item label="提交人">{{ currentReview.submitter }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ currentReview.submittedAt }}</el-descriptions-item>
          <el-descriptions-item label="状态"><el-tag :type="getStatusTagType(currentReview.status)" effect="plain">{{ getStatusLabel(currentReview.status) }}</el-tag></el-descriptions-item>
          <el-descriptions-item label="进度">{{ currentReview.framesReviewed }} / {{ currentReview.framesTotal }} ({{ currentReview.progress }}%)</el-descriptions-item>
        </el-descriptions>
        <el-divider />
        <h4>逐帧复核记录</h4>
        <el-table :data="mockFrameReviews" border stripe size="small">
          <el-table-column prop="frame" label="帧号" width="80" />
          <el-table-column prop="result" label="复核结果" width="120">
            <template #default="scope"><el-tag :type="scope.row.result === 'PASS' ? 'success' : 'danger'" effect="plain">{{ scope.row.result }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="issues" label="问题描述" min-width="200" show-overflow-tooltip />
          <el-table-column prop="reviewer" label="复核人" width="100" />
          <el-table-column prop="reviewedAt" label="复核时间" width="180" />
        </el-table>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.review-view{height:100%}
.page-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:$kab-space-lg}h1{font-size:24px;font-weight:600;color:$kab-text-primary;margin:0}
.search-card{margin-bottom:$kab-space-md}
.detail-content{padding:$kab-space-md 0}
.load-more{display:flex;align-items:center;justify-content:center;gap:$kab-space-sm;padding:$kab-space-md;color:$kab-text-muted;cursor:pointer
  &:hover{color:$kab-text-secondary}
}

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