<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'
import {
  Document,
  Files,
  List,
  ArrowUp,
  Folder,
  Clock,
  DataAnalysis,
  ArrowRight,
} from '@element-plus/icons-vue'

const authStore = useAuthStore()
const projectStore = useProjectStore()
const router = useRouter()

const stats = ref({
  projects: 0,
  templates: 0,
  datasets: 0,
  tasks: 0,
  annotations: 0,
  pendingReview: 0,
})

const recentProjects = ref<Array<{ id: number; name: string; updatedAt: string }>>([])
const recentTasks = ref<Array<{ id: number; name: string; status: string; projectName: string }>>([])
const loading = ref(false)

async function fetchDashboard() {
  loading.value = true
  try {
    // TODO: 接入真实 API
    // const [statsRes, projectsRes, tasksRes] = await Promise.all([
    //   apiClient.get('/dashboard/stats'),
    //   apiClient.get('/projects/recent', { params: { limit: 5 } }),
    //   apiClient.get('/tasks/recent', { params: { limit: 5 } }),
    // ])
    // 模拟数据
    stats.value = {
      projects: projectStore.projects.length,
      templates: 12,
      datasets: 8,
      tasks: 24,
      annotations: 1560,
      pendingReview: 7,
    }
    recentProjects.value = projectStore.projects.slice(0, 5).map((p) => ({
      id: p.id,
      name: p.name,
      updatedAt: new Date().toISOString(),
    }))
    recentTasks.value = [
      { id: 1, name: '点云分割标注', status: 'IN_PROGRESS', projectName: '默认项目' },
      { id: 2, name: '2D 检测框标注', status: 'PENDING', projectName: '默认项目' },
      { id: 3, name: '语义分割复核', status: 'REVIEWING', projectName: '默认项目' },
    ]
  } catch (error) {
    console.error('Failed to fetch dashboard:', error)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchDashboard()
})

const statCards = computed(() => [
  { key: 'projects', label: '项目数', value: stats.value.projects, icon: Folder, iconClass: 'blue', trend: 12 },
  { key: 'templates', label: '模板数', value: stats.value.templates, icon: Document, iconClass: 'purple', trend: 5 },
  { key: 'datasets', label: '数据集', value: stats.value.datasets, icon: Files, iconClass: 'green', trend: 8 },
  { key: 'tasks', label: '任务数', value: stats.value.tasks, icon: List, iconClass: 'orange', trend: -3 },
])

function getStatusType(status: string): 'success' | 'info' | 'warning' | 'danger' | 'primary' {
  const map: Record<string, 'success' | 'info' | 'warning' | 'danger' | 'primary'> = {
    COMPLETED: 'success',
    APPROVED: 'success',
    IN_PROGRESS: 'primary',
    REVIEWING: 'warning',
    PENDING: 'info',
    ASSIGNED: 'info',
    SUBMITTED: 'warning',
    REJECTED: 'danger',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string): string {
  const map: Record<string, string> = {
    COMPLETED: '已完成',
    APPROVED: '已通过',
    IN_PROGRESS: '进行中',
    REVIEWING: '复核中',
    PENDING: '待分配',
    ASSIGNED: '已分配',
    SUBMITTED: '已提交',
    REJECTED: '已驳回',
  }
  return map[status] || status
}

function goToWorkbench(taskId: number) {
  router.push({ name: 'Workbench', params: { taskId } })
}

function switchToProject(projectId: number) {
  projectStore.switchProject(projectId)
  router.push('/dashboard')
}

// 快捷功能卡片
const quickActions = [
  {
    key: 'versions',
    title: '版本管理',
    desc: '管理数据集/模型/提示词版本，支持发布、归档、对比',
    icon: Clock,
    iconClass: 'purple',
    route: { name: 'Versions' },
    status: 'beta',
  },
  {
    key: 'experiments',
    title: '实验管理',
    desc: '创建消融实验矩阵，多版本全排列对比，6大指标可视化',
    icon: DataAnalysis,
    iconClass: 'green',
    route: { name: 'Experiments' },
    status: 'beta',
  },
  {
    key: 'workbench',
    title: '标注工作台',
    desc: '2D/3D双视图标注，LOD点云流式加载，Schema动态表单',
    icon: ArrowRight,
    iconClass: 'blue',
    route: { name: 'Workbench' },
    status: 'dev',
  },
]

function navigateTo(route: object) {
  router.push(route)
}
</script>

<template>
  <div class="dashboard">
    <div class="page-header">
      <h1>仪表盘</h1>
      <p class="subtitle">欢迎回来，{{ authStore.user?.displayName || '用户' }}</p>
    </div>

    <el-row :gutter="24" class="stats-grid">
      <el-col :xs="24" :sm="12" :lg="6" v-for="stat in statCards" :key="stat.key">
        <el-card class="stat-card">
          <div class="stat-content">
            <div class="stat-icon" :class="stat.iconClass">
              <el-icon :size="24"><component :is="stat.icon" /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stat.value }}</div>
              <div class="stat-label">{{ stat.label }}</div>
            </div>
          </div>
          <div v-if="stat.trend" class="stat-trend" :class="stat.trend > 0 ? 'positive' : 'negative'">
            <el-icon><ArrowUp /></el-icon>
            <span>{{ stat.trend > 0 ? '+' : '' }}{{ stat.trend }}%</span>
            <span class="trend-label">较上周</span>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="24" class="content-grid">
      <!-- 快捷功能入口 -->
      <el-col :xs="24" :lg="24">
        <el-card class="section-card quick-actions-card">
          <template #header>
            <div class="section-header">
              <h2>快捷功能</h2>
              <el-tag effect="plain" size="small" style="margin-left: 8px;">Beta</el-tag>
            </div>
          </template>
          <div class="quick-actions-grid">
            <el-col :xs="24" :sm="12" :lg="8" v-for="action in quickActions" :key="action.key">
              <el-card class="action-card" @click="navigateTo(action.route)" :class="{ 'action-card-dev': action.status === 'dev', 'action-card-beta': action.status === 'beta' }">
                <div class="action-icon" :class="action.iconClass">
                  <el-icon :size="28"><component :is="action.icon" /></el-icon>
                </div>
                <div class="action-content">
                  <h3>{{ action.title }}</h3>
                  <p>{{ action.desc }}</p>
                </div>
                <el-tag v-if="action.status" :type="action.status === 'dev' ? 'warning' : 'info'" effect="plain" size="small" class="action-status">
                  {{ action.status === 'dev' ? '开发中' : action.status === 'beta' ? 'Beta' : '稳定' }}
                </el-tag>
              </el-card>
            </el-col>
          </div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="14">
        <el-card class="section-card">
          <template #header>
            <div class="section-header">
              <h2>最近任务</h2>
              <el-button size="small" link>查看全部</el-button>
            </div>
          </template>
          <el-table :data="recentTasks" border stripe size="small" v-loading="loading">
            <el-table-column prop="name" label="任务名称" min-width="180" />
            <el-table-column prop="projectName" label="所属项目" width="140" />
            <el-table-column prop="status" label="状态" width="120">
              <template #default="{ row }">
                <el-tag :type="getStatusType(row.status)" effect="plain">{{ getStatusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="goToWorkbench(row.id)">
                  进入
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="10">
        <el-card class="section-card">
          <template #header>
            <div class="section-header">
              <h2>最近项目</h2>
              <el-button size="small" link>查看全部</el-button>
            </div>
          </template>
          <el-table :data="recentProjects" border stripe size="small" v-loading="loading">
            <el-table-column prop="name" label="项目名称" min-width="150" />
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="switchToProject(row.id)">
                  切换
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.dashboard {
  height: 100%;
}

.page-header {
  margin-bottom: $kab-space-lg;

  h1 {
    font-size: 24px;
    font-weight: 600;
    color: $kab-text-primary;
    margin: 0 0 $kab-space-xs;
  }

  .subtitle {
    color: $kab-text-secondary;
    margin: 0;
  }
}

.stats-grid {
  margin-bottom: $kab-space-lg;
}

.stat-card {
  height: 100%;
  transition: transform $kab-transition-fast, box-shadow $kab-transition-fast;

  &:hover {
    transform: translateY(-2px);
    box-shadow: $kab-shadow-md;
  }

  .stat-content {
    display: flex;
    align-items: center;
    gap: $kab-space-md;
  }

  .stat-icon {
    width: 48px;
    height: 48px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: $kab-radius-md;

    &.blue {
      background: color-mix(in srgb, $kab-primary 20%, $kab-bg-primary);
      color: $kab-primary;
    }
    &.purple {
      background: color-mix(in srgb, #9333ea 20%, $kab-bg-primary);
      color: #a855f7;
    }
    &.green {
      background: color-mix(in srgb, $kab-success 20%, $kab-bg-primary);
      color: $kab-success;
    }
    &.orange {
      background: color-mix(in srgb, $kab-warning 20%, $kab-bg-primary);
      color: $kab-warning;
    }
  }

  .stat-info {
    flex: 1;
    min-width: 0;
  }

  .stat-value {
    font-size: 24px;
    font-weight: 700;
    color: $kab-text-primary;
    line-height: 1.2;
  }

  .stat-label {
    font-size: 13px;
    color: $kab-text-muted;
    margin-top: 4px;
  }

  .stat-trend {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-top: $kab-space-sm;
    padding-top: $kab-space-sm;
    border-top: 1px solid $kab-border-color;
    font-size: 12px;
    font-weight: 500;

    &.positive {
      color: $kab-success;
    }
    &.negative {
      color: $kab-danger;
    }

    .trend-label {
      color: $kab-text-muted;
      font-weight: 400;
    }
  }
}

.content-grid {
  .section-card {
    height: 100%;
  }
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;

  h2 {
    font-size: 16px;
    font-weight: 600;
    color: $kab-text-primary;
    margin: 0;
  }
}

:deep(.el-table__header-wrapper th) {
  font-weight: 600;
  color: $kab-text-secondary;
}

.quick-actions-card {
  margin-bottom: $kab-space-lg;
}

.quick-actions-grid {
  display: flex;
  flex-wrap: wrap;
  gap: $kab-space-md;
}

.action-card {
  height: 100%;
  cursor: pointer;
  transition: all $kab-transition-fast;
  position: relative;
  overflow: hidden;

  &:hover {
    transform: translateY(-4px);
    box-shadow: $kab-shadow-lg;

    .action-icon {
      transform: scale(1.1);
    }
  }

  &.action-card-dev::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 3px;
    background: linear-gradient(90deg, $kab-warning, #f0ad4e);
  }

  &.action-card-beta::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 3px;
    background: linear-gradient(90deg, $kab-primary, #6366f1);
  }
}

.action-icon {
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: $kab-radius-md;
  margin-bottom: $kab-space-md;
  transition: transform $kab-transition-fast;

  &.purple {
    background: color-mix(in srgb, #9333ea 15%, $kab-bg-primary);
    color: #a855f7;
  }
  &.green {
    background: color-mix(in srgb, $kab-success 15%, $kab-bg-primary);
    color: $kab-success;
  }
  &.blue {
    background: color-mix(in srgb, $kab-primary 15%, $kab-bg-primary);
    color: $kab-primary;
  }
}

.action-content {
  h3 {
    font-size: 16px;
    font-weight: 600;
    color: $kab-text-primary;
    margin: 0 0 $kab-space-xs;
  }
  p {
    font-size: 13px;
    color: $kab-text-secondary;
    margin: 0;
    line-height: 1.5;
  }
}

.action-status {
  position: absolute;
  top: $kab-space-md;
  right: $kab-space-md;
  font-size: 10px;
}
</style>