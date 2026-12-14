<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage } from 'element-plus'
import { Plus, Search, DArrowRight, Warning } from '@element-plus/icons-vue'

const reflowForm = reactive({ name: '', triggerType: 'MANUAL', reflowMode: 'INCREMENTAL', datasetVersion: '', modelVersion: '' })

const cursorStore = useCursorStore()
const CURSOR_KEY = 'reflows'

const searchQuery = ref('')
const loading = ref(false)
const createDialogVisible = ref(false)
const creating = ref(false)

interface ReflowTask {
  id: number
  name: string
  triggerType: string
  reflowMode: string
  datasetVersion: string
  modelVersion: string
  status: string
  progress: number
  metricsBefore: Record<string, number>
  metricsAfter: Record<string, number>
  createdAt: string
}

const columns = [
  { prop: 'name', label: '回流任务', minWidth: '180' },
  { prop: 'triggerType', label: '触发类型', width: '120' },
  { prop: 'reflowMode', label: '回流模式', width: '120' },
  { prop: 'datasetVersion', label: '数据集版本', width: '140' },
  { prop: 'modelVersion', label: '模型版本', width: '140' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'progress', label: '进度', width: '160' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '180', fixed: 'right' as const },
]

async function fetchReflows(append = false) {
  loading.value = true
  try {
    const mockData: ReflowTask[] = [
      { id: 1, name: '周度自动回流-2024W12', triggerType: 'SCHEDULED', reflowMode: 'INCREMENTAL', datasetVersion: 'KITTI v1.1.0', modelVersion: 'PointPillars v2.1', status: 'COMPLETED', progress: 100, metricsBefore: { 'AP_3D@0.7': 0.78 }, metricsAfter: { 'AP_3D@0.7': 0.81 }, createdAt: '2024-03-18' },
      { id: 2, name: '手动触发回流-新数据集', triggerType: 'MANUAL', reflowMode: 'FULL', datasetVersion: '自采集 v1.0.0', modelVersion: 'CenterPoint v1.0', status: 'RUNNING', progress: 45, metricsBefore: {}, metricsAfter: {}, createdAt: '2024-03-20' },
      { id: 3, name: '性能回退触发', triggerType: 'PERFORMANCE_DROP', reflowMode: 'INCREMENTAL', datasetVersion: 'KITTI v1.0.0', modelVersion: 'BEVFormer v1.2', status: 'PENDING', progress: 0, metricsBefore: {}, metricsAfter: {}, createdAt: '2024-03-21' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载回流任务失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { cursorStore.reset(CURSOR_KEY); fetchReflows() }
function handleLoadMore() { fetchReflows(true) }

function openCreateDialog() { createDialogVisible.value = true }

async function handleCreate() {
  creating.value = true
  try {
    await new Promise(r => setTimeout(r, 1000))
    ElMessage.success('回流任务已创建')
    createDialogVisible.value = false
    cursorStore.reset(CURSOR_KEY)
    fetchReflows()
  } catch (error) {
    ElMessage.error('创建失败')
  } finally {
    creating.value = false
  }
}

function handleView(_task: ReflowTask) { ElMessage.info('查看回流详情（待实现）') }
function handleStop(_task: ReflowTask) { ElMessage.info('停止回流（待实现）') }
function handleCompare(_task: ReflowTask) { ElMessage.info('指标对比（待实现）') }

function getStatusTagType(status: string) { const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = { COMPLETED: 'success', RUNNING: 'primary', PENDING: 'info', FAILED: 'danger', STOPPED: 'warning' }; return map[status] || 'info' }
function getStatusLabel(status: string) { const map: Record<string, string> = { COMPLETED: '完成', RUNNING: '运行中', PENDING: '等待中', FAILED: '失败', STOPPED: '已停止' }; return map[status] || status }
function getTriggerLabel(type: string) { const map: Record<string, string> = { SCHEDULED: '定时', MANUAL: '手动', PERFORMANCE_DROP: '性能回退', DATA_DRIFT: '数据漂移' }; return map[type] || type }
function getModeLabel(mode: string) { return mode === 'FULL' ? '全量' : '增量' }
function formatMetrics(m: Record<string, number>) { return Object.entries(m).map(([k, v]) => `${k}: ${(v * 100).toFixed(1)}%`).join(' → ') || '-' }

onMounted(() => { fetchReflows() })
</script>

<template>
  <div class="reflow-view">
    <div class="page-header">
      <h1>回流测试</h1>
      <div style="display: flex; align-items: center; gap: 12px;">
        <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建回流</el-button>
        <el-tag effect="plain" type="warning" class="dev-badge">
          <el-icon><Warning /></el-icon>
          开发中
        </el-tag>
      </div>
    </div>

    <el-alert title="回流测试功能正在开发中，当前为演示界面" type="warning" show-icon :closable="false" class="dev-banner" />

    <el-card class="search-card"><el-form :inline="true" size="small"><el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="任务名称" clearable @keyup.enter="handleSearch" style="width: 300px" /></el-form-item><el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';handleSearch()">重置</el-button></el-form-item></el-form></el-card>
    <el-card>
      <el-table :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'triggerType'">{{ getTriggerLabel(scope.row.triggerType) }}</template>
          <template #default="scope" v-if="col.prop === 'reflowMode'">{{ getModeLabel(scope.row.reflowMode) }}</template>
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'progress'"><el-progress :percentage="scope.row.progress" :stroke-width="12" :show-text="true" /></template>
          <template #default="scope" v-if="col.prop === 'metricsBefore'">{{ formatMetrics(scope.row.metricsBefore) }}</template>
          <template #default="scope" v-if="col.prop === 'metricsAfter'">{{ formatMetrics(scope.row.metricsAfter) }}</template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="handleView(scope.row)">详情</el-button><el-divider direction="vertical" />
            <el-button size="small" link @click="handleCompare(scope.row)" v-if="scope.row.status === 'COMPLETED'">对比</el-button><el-divider direction="vertical" v-if="scope.row.status === 'COMPLETED'" />
            <el-button size="small" link @click="handleStop(scope.row)" v-if="scope.row.status === 'RUNNING'">停止</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>

    <el-dialog v-model="createDialogVisible" title="新建回流任务" width="600px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="任务名称" required><el-input v-model="reflowForm.name" placeholder="请输入任务名称" /></el-form-item>
        <el-form-item label="触发类型" required><el-select v-model="reflowForm.triggerType" placeholder="请选择" style="width: 100%"><el-option label="定时触发" value="SCHEDULED" /><el-option label="手动触发" value="MANUAL" /><el-option label="性能回退" value="PERFORMANCE_DROP" /><el-option label="数据漂移" value="DATA_DRIFT" /></el-select></el-form-item>
        <el-form-item label="回流模式" required><el-select v-model="reflowForm.reflowMode" placeholder="请选择" style="width: 100%"><el-option label="全量回流" value="FULL" /><el-option label="增量回流" value="INCREMENTAL" /></el-select></el-form-item>
        <el-form-item label="数据集版本" required><el-select v-model="reflowForm.datasetVersion" placeholder="请选择" style="width: 100%"><el-option label="KITTI v1.0.0" value="1" /><el-option label="KITTI v1.1.0" value="2" /><el-option label="自采集 v1.0.0" value="3" /></el-select></el-form-item>
        <el-form-item label="模型版本" required><el-select v-model="reflowForm.modelVersion" placeholder="请选择" style="width: 100%"><el-option label="PointPillars v2.1" value="1" /><el-option label="CenterPoint v1.0" value="2" /><el-option label="BEVFormer v1.2" value="3" /></el-select></el-form-item>
      </el-form>
      <template #footer><div class="dialog-footer"><el-button @click="createDialogVisible=false">取消</el-button><el-button type="primary" @click="handleCreate" :loading="creating">创建</el-button></div></template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.reflow-view{height:100%}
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