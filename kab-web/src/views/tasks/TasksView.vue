<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, DArrowRight, Plus, List } from '@element-plus/icons-vue'

const cursorStore = useCursorStore()
const router = useRouter()
const CURSOR_KEY = 'tasks'

const searchQuery = ref('')
const statusFilter = ref('')
const loading = ref(false)

interface Task {
  id: number
  name: string
  datasetName: string
  templateName: string
  status: string
  priority: string
  assignee: string
  progress: number
  createdAt: string
}

const columns = [
  { prop: 'name', label: '任务名称', minWidth: '180' },
  { prop: 'datasetName', label: '数据集', width: '140' },
  { prop: 'templateName', label: '模板', width: '140' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'priority', label: '优先级', width: '100' },
  { prop: 'assignee', label: '负责人', width: '120' },
  { prop: 'progress', label: '进度', width: '160' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '180', fixed: 'right' as const },
]

async function fetchTasks(append = false) {
  loading.value = true
  try {
    const mockData: Task[] = [
      { id: 1, name: '点云3D检测标注-批次1', datasetName: 'KITTI训练集', templateName: '点云3D检测框', status: 'IN_PROGRESS', priority: 'P0', assignee: '张三', progress: 65, createdAt: '2024-01-20' },
      { id: 2, name: '2D检测框标注-批次1', datasetName: '自采集图像数据', templateName: '2D目标检测', status: 'ASSIGNED', priority: 'P1', assignee: '李四', progress: 0, createdAt: '2024-02-10' },
      { id: 3, name: '语义分割标注-批次1', datasetName: '仿真场景数据集', templateName: '语义分割', status: 'PENDING', priority: 'P2', assignee: '未分配', progress: 0, createdAt: '2024-03-01' },
      { id: 4, name: '点云3D检测标注-批次2', datasetName: 'KITTI训练集', templateName: '点云3D检测框', status: 'REVIEWING', priority: 'P0', assignee: '王五', progress: 100, createdAt: '2024-03-10' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载任务列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { cursorStore.reset(CURSOR_KEY); fetchTasks() }
function handleLoadMore() { fetchTasks(true) }

function goToWorkbench(taskId: number) { router.push({ name: 'Workbench', params: { taskId } }) }
function handleAssign(_task: Task) { ElMessage.info('分配任务（待实现）') }

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = {
    COMPLETED: 'success', APPROVED: 'success', IN_PROGRESS: 'primary',
    REVIEWING: 'warning', PENDING: 'info', ASSIGNED: 'info',
    SUBMITTED: 'warning', REJECTED: 'danger',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    COMPLETED: '已完成', APPROVED: '已通过', IN_PROGRESS: '进行中',
    REVIEWING: '复核中', PENDING: '待分配', ASSIGNED: '已分配',
    SUBMITTED: '已提交', REJECTED: '已驳回',
  }
  return map[status] || status
}

function getPriorityTagType(priority: string) {
  return priority === 'P0' ? 'danger' : priority === 'P1' ? 'warning' : 'info'
}

onMounted(() => { fetchTasks() })
</script>

<template>
  <div class="tasks-view">
    <div class="page-header">
      <h1>任务管理</h1>
      <el-button type="primary" @click="goToWorkbench(0)"><el-icon><Plus /></el-icon> 创建任务</el-button>
    </div>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索"><el-input v-model="searchQuery" placeholder="任务名称" clearable @keyup.enter="handleSearch" style="width: 250px" /></el-form-item>
        <el-form-item label="状态"><el-select v-model="statusFilter" placeholder="全部状态" style="width: 150px" clearable><el-option label="待分配" value="PENDING" /><el-option label="已分配" value="ASSIGNED" /><el-option label="进行中" value="IN_PROGRESS" /><el-option label="已提交" value="SUBMITTED" /><el-option label="复核中" value="REVIEWING" /><el-option label="已通过" value="APPROVED" /><el-option label="已驳回" value="REJECTED" /><el-option label="已完成" value="COMPLETED" /></el-select></el-form-item>
        <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';statusFilter='';handleSearch()">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <div v-if="!loading && cursorStore.items(CURSOR_KEY).length === 0" class="empty-state">
        <el-empty :image-size="120" description="暂无任务">
          <template #image>
            <el-icon class="empty-icon"><List /></el-icon>
          </template>
          <template #default>
            <el-button type="primary" @click="goToWorkbench(0)"><el-icon><Plus /></el-icon> 创建第一个任务</el-button>
          </template>
        </el-empty>
      </div>
      <el-table v-else :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'"><el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'priority'"><el-tag :type="getPriorityTagType(scope.row.priority)" effect="plain">{{ scope.row.priority }}</el-tag></template>
          <template #default="scope" v-if="col.prop === 'progress'"><el-progress :percentage="scope.row.progress" :stroke-width="12" :show-text="true" /></template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="goToWorkbench(scope.row.id)">进入工作台</el-button>
            <el-divider direction="vertical" />
            <el-button size="small" link @click="handleAssign(scope.row)">分配</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
    </el-card>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.tasks-view{height:100%}
.page-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:$kab-space-lg}h1{font-size:24px;font-weight:600;color:$kab-text-primary;margin:0}
.search-card{margin-bottom:$kab-space-md}
.load-more{display:flex;align-items:center;justify-content:center;gap:$kab-space-sm;padding:$kab-space-md;color:$kab-text-muted;cursor:pointer
  &:hover{color:$kab-text-secondary}
}

.empty-state {
  padding: $kab-space-xl;
  text-align: center;
}

.empty-icon {
  font-size: 48px;
  color: $kab-text-muted;
}
</style>