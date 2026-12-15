<script setup lang="ts">
import { ref, reactive, onMounted, computed, watch } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'
import { ElMessage } from 'element-plus'
import { Plus, Search, DArrowRight, Refresh, StarFilled } from '@element-plus/icons-vue'
import {
  listExperiments,
  createExperiments,
  getExperimentMatrix,
  listDatasetVersions,
  listModelVersions,
  listPromptVersions,
} from '@/api/version'
import type { components } from '@/api/types'

type ExperimentMatrixVO = components['schemas']['ExperimentMatrixVO']

const route = useRoute()
const router = useRouter()
const cursorStore = useCursorStore()
const authStore = useAuthStore()
const projectStore = useProjectStore()
const CURSOR_KEY = 'experiments'

// URL query 中的 matrix 参数表示要展示的矩阵分组
const matrixGroup = ref<string | null>(route.query.matrix as string || null)

// 列表/矩阵视图切换
const showMatrix = computed(() => !!matrixGroup.value)

const searchQuery = ref('')
const loading = ref(false)
const createDialogVisible = ref(false)
const creating = ref(false)

// 矩阵创建表单
const matrixForm = reactive({
  ablationGroup: '',
  datasetVersionIds: [] as number[],
  modelVersionIds: [] as number[],
  promptVersionIds: [] as number[],
  sampleSize: 100,
  configSnapshot: '{}',
})

// 下拉选项（从版本接口获取）
const datasetVersionOptions = ref<Array<{ id: number; label: string }>>([])
const modelVersionOptions = ref<Array<{ id: number; label: string }>>([])
const promptVersionOptions = ref<Array<{ id: number; label: string }>>([])

// 矩阵数据
const matrixData = ref<ExperimentMatrixVO | null>(null)
const matrixLoading = ref(false)

// 列定义类型
interface TableColumn {
  prop: string
  label: string
  width?: string
  minWidth?: string
  fixed?: 'right' | 'left'
}

// 实验列表列定义
const columns: TableColumn[] = [
  { prop: 'name', label: '实验名称', minWidth: '180' },
  { prop: 'datasetVersion', label: '数据集版本', width: '140' },
  { prop: 'modelVersion', label: '模型版本', width: '140' },
  { prop: 'promptVersion', label: '提示词版本', width: '140' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'metrics', label: '关键指标', minWidth: '200' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '180', fixed: 'right' },
]

// 矩阵表格列（动态根据 metrics keys）
const matrixColumns = computed((): TableColumn[] => {
  if (!matrixData.value || !matrixData.value.columns) return []
  const baseCols: TableColumn[] = [
    { prop: 'seq', label: '序号', width: '60' },
    { prop: 'name', label: '实验名称', minWidth: '180' },
    { prop: 'datasetVersionNo', label: '数据集版本', width: '140' },
    { prop: 'modelVersionNo', label: '模型版本', width: '140' },
    { prop: 'promptVersionNo', label: '提示词版本', width: '140' },
    { prop: 'status', label: '状态', width: '120' },
  ]
  const metricCols: TableColumn[] = matrixData.value.columns.map((col: string) => ({
    prop: col,
    label: col.toUpperCase(),
    width: '100',
  }))
  return [...baseCols, ...metricCols, { prop: 'actions', label: '操作', width: '120', fixed: 'right' }]
})

async function fetchVersionOptions() {
  try {
    const [dsRes, mvRes, pvRes] = await Promise.all([
      listDatasetVersions({ status: 'ACTIVE', limit: 100 }),
      listModelVersions({ status: 'ACTIVE', limit: 100 }),
      listPromptVersions({ status: 'ACTIVE', limit: 100 }),
    ])
    datasetVersionOptions.value = (dsRes.items || []).map((v) => ({ id: v.id!, label: `${v.versionNo} (${v.name})` }))
    modelVersionOptions.value = (mvRes.items || []).map((v) => ({ id: v.id!, label: `${v.versionNo} (${v.name})` }))
    promptVersionOptions.value = (pvRes.items || []).map((v) => ({ id: v.id!, label: `${v.versionNo} (${v.name})` }))
  } catch (error) {
    console.error('加载版本选项失败', error)
  }
}

async function fetchExperiments(append = false) {
  // 确保项目上下文已设置（后端需要 JWT 中的 projectId）
  if (!projectStore.currentProjectId) {
    if (authStore.projects.length > 0) {
      try {
        await projectStore.switchProject(authStore.projects[0].id)
      } catch (e) {
        ElMessage.error('项目上下文初始化失败，请重新选择项目')
        console.error(e)
        loading.value = false
        return
      }
    } else {
      ElMessage.warning('请先在项目管理中选择或创建项目')
      loading.value = false
      return
    }
  }

  loading.value = true
  try {
    const res = await listExperiments({ ablationGroup: searchQuery.value || undefined, limit: 20 })
    cursorStore.setData(CURSOR_KEY, res.items || [], res.nextCursor, res.hasMore, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载实验列表失败')
  } finally {
    loading.value = false
  }
}

async function fetchMatrix() {
  if (!matrixGroup.value) return
  matrixLoading.value = true
  try {
    const res = await getExperimentMatrix({ ablationGroup: matrixGroup.value })
    matrixData.value = res
  } catch (error) {
    ElMessage.error('加载矩阵对比失败')
    console.error(error)
  } finally {
    matrixLoading.value = false
  }
}

function handleSearch() {
  cursorStore.reset(CURSOR_KEY)
  fetchExperiments()
}

function handleLoadMore() {
  fetchExperiments(true)
}

function openCreateDialog() {
  if (datasetVersionOptions.value.length === 0 || modelVersionOptions.value.length === 0) {
    fetchVersionOptions()
  }
  createDialogVisible.value = true
}

async function handleCreateMatrix() {
  if (!matrixForm.ablationGroup.trim()) {
    ElMessage.warning('请输入消融分组名称')
    return
  }
  if (matrixForm.datasetVersionIds.length === 0) {
    ElMessage.warning('请至少选择一个数据集版本')
    return
  }
  if (matrixForm.modelVersionIds.length === 0) {
    ElMessage.warning('请至少选择一个模型版本')
    return
  }

  // 确保项目上下文已设置（后端需要 JWT 中的 projectId）
  if (!projectStore.currentProjectId) {
    // 尝试从 authStore 获取项目列表并自动选择第一个
    if (authStore.projects.length > 0) {
      try {
        await projectStore.switchProject(authStore.projects[0].id)
      } catch (e) {
        ElMessage.error('项目上下文初始化失败，请重新选择项目')
        console.error(e)
        return
      }
    } else {
      ElMessage.warning('请先在项目管理中选择或创建项目')
      router.push({ name: 'Projects' })
      return
    }
  }

  creating.value = true
  // 添加超时保护，防止请求无限挂起
  const timeoutMs = 25000
  const timeoutPromise = new Promise<never>((_, reject) =>
    setTimeout(() => reject(new Error('请求超时，请检查网络或稍后重试')), timeoutMs),
  )

  try {
    const res = await Promise.race([
      createExperiments({
        ablationGroup: matrixForm.ablationGroup,
        datasetVersionIds: matrixForm.datasetVersionIds,
        modelVersionIds: matrixForm.modelVersionIds,
        promptVersionIds: matrixForm.promptVersionIds.length > 0 ? matrixForm.promptVersionIds : undefined,
        sampleSize: matrixForm.sampleSize,
        configSnapshot: matrixForm.configSnapshot,
      }),
      timeoutPromise,
    ])
    ElMessage.success(`实验矩阵创建成功，共生成 ${res.experimentCount} 个实验`)
    createDialogVisible.value = false
    // 重置表单
    Object.assign(matrixForm, {
      ablationGroup: '',
      datasetVersionIds: [],
      modelVersionIds: [],
      promptVersionIds: [],
      sampleSize: 100,
      configSnapshot: '{}',
    })
    // 跳转到矩阵对比页
    router.push({ name: 'Experiments', query: { matrix: res.group } })
  } catch (error: unknown) {
    const err = error as { code?: number; message?: string }
    // 区分超时错误和业务错误
    if (err.message?.includes('超时')) {
      ElMessage.error(err.message)
    } else if (err.code === 10002 || err.message?.includes('项目上下文') || err.message?.includes('未绑定项目')) {
      ElMessage.error('项目上下文缺失，请重新选择项目')
      // 尝试恢复项目上下文
      try {
        await projectStore.tryRestoreLastProject()
      } catch {}
    } else {
      ElMessage.error(err.message || '创建失败，请稍后重试')
    }
    console.error('创建实验矩阵失败:', error)
  } finally {
    creating.value = false
  }
}

function handleBackToList() {
  matrixGroup.value = null
  matrixData.value = null
  router.push({ name: 'Experiments', query: {} })
}

function handleRefreshMatrix() {
  fetchMatrix()
}

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger' | 'primary'> = {
    COMPLETED: 'success',
    COMPARED: 'success',
    RUNNING: 'primary',
    PENDING: 'info',
    FAILED: 'danger',
    STOPPED: 'warning',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    COMPLETED: '完成',
    COMPARED: '已对比',
    RUNNING: '运行中',
    PENDING: '等待中',
    FAILED: '失败',
    STOPPED: '已停止',
  }
  return map[status] || status
}

function formatMetrics(metrics: Record<string, number> | null | undefined) {
  if (!metrics) return '-'
  return Object.entries(metrics).map(([k, v]) => `${k}: ${v}`).join(' | ') || '-'
}

// 监听路由 query 变化
watch(() => route.query.matrix, (val) => {
  matrixGroup.value = val as string || null
  if (matrixGroup.value) {
    fetchMatrix()
  } else {
    matrixData.value = null
    // 返回列表视图时重新加载实验列表
    fetchExperiments()
  }
}, { immediate: true })

onMounted(async () => {
  await fetchVersionOptions()
  fetchExperiments()
})
</script>

<template>
  <div class="experiments-view">
    <!-- 矩阵对比视图 -->
    <div v-if="showMatrix" class="matrix-view">
      <div class="page-header">
        <h1>矩阵对比：{{ matrixGroup }}</h1>
        <div class="header-actions">
          <el-button @click="handleBackToList"><el-icon><Refresh /></el-icon> 返回列表</el-button>
          <el-button type="primary" @click="handleRefreshMatrix" :loading="matrixLoading"><el-icon><Refresh /></el-icon> 刷新</el-button>
          <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建矩阵</el-button>
        </div>
      </div>

      <el-card v-if="matrixData">
        <el-table :data="matrixData.rows || []" :loading="matrixLoading" border stripe>
          <el-table-column v-for="col in matrixColumns" :key="col.prop" :prop="col.prop" :label="col.label" :width="col.width" :fixed="col.fixed" :min-width="col.minWidth">
            <template #default="_scope" v-if="col.prop === 'status'">
              <el-tag :type="getStatusTagType(_scope.row.status)" effect="plain">{{ getStatusLabel(_scope.row.status) }}</el-tag>
            </template>
            <template #default="_scope" v-if="matrixData.columns?.includes(col.prop)">
              <span :class="{ 'best-metric': _scope.row.bestFlags?.[col.prop] }">
                {{ _scope.row.metrics?.[col.prop] !== undefined ? _scope.row.metrics[col.prop].toFixed(4) : '-' }}
                <el-icon v-if="_scope.row.bestFlags?.[col.prop]" class="best-icon"><StarFilled /></el-icon>
              </span>
            </template>
            <template #default="_scope" v-if="col.prop === 'actions'">
              <el-button size="small" link type="primary">详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="matrix-legend">
          <el-tag effect="plain" style="background: #e1f3d8; color: #67c23a"><el-icon><StarFilled /></el-icon> 标星 = 该列最优值</el-tag>
          <span class="legend-desc">指标方向：OKS/mAP/AttrAcc 越大越好 | ID Switch 越小越好</span>
        </div>
      </el-card>

      <div v-else class="empty-state">加载矩阵数据中...</div>
    </div>

    <!-- 实验列表视图 -->
    <div v-else class="list-view">
      <div class="page-header">
        <h1>实验管理</h1>
        <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 新建消融实验</el-button>
      </div>

      <el-card class="search-card">
        <el-form :inline="true" size="small">
          <el-form-item label="消融分组"><el-input v-model="searchQuery" placeholder="消融分组" clearable @keyup.enter="handleSearch" style="width: 200px" /></el-form-item>
          <el-form-item><el-button @click="handleSearch"><el-icon><Search /></el-icon> 搜索</el-button><el-button @click="searchQuery='';handleSearch()">重置</el-button></el-form-item>
        </el-form>
      </el-card>

      <el-card>
        <el-table :data="cursorStore.items(CURSOR_KEY)" :loading="loading" border stripe @scroll="handleLoadMore">
          <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
            <template #default="_scope" v-if="col.prop === 'status'">
              <el-tag :type="getStatusTagType(_scope.row.status)" effect="plain">{{ getStatusLabel(_scope.row.status) }}</el-tag>
            </template>
            <template #default="_scope" v-if="col.prop === 'metrics'">{{ formatMetrics(_scope.row.metrics) }}</template>
            <template #default="_scope" v-if="col.prop === 'actions'">
              <el-button size="small" link type="primary">详情</el-button>
              <el-divider direction="vertical" />
              <el-button size="small" link :danger="true">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore"><el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button><span>加载更多</span></div>
      </el-card>
    </div>

    <!-- 创建矩阵弹窗 -->
    <el-dialog v-model="createDialogVisible" title="新建消融实验矩阵" width="700px" destroy-on-close>
      <el-form label-width="130px">
        <el-form-item label="消融分组" required>
          <el-input v-model="matrixForm.ablationGroup" placeholder="如：abl-20261213-001" />
        </el-form-item>

        <el-form-item label="数据集版本" required>
          <el-select v-model="matrixForm.datasetVersionIds" multiple placeholder="请选择（可多选）" style="width: 100%" collapse-tags>
            <el-option v-for="opt in datasetVersionOptions" :key="opt.id" :label="opt.label" :value="opt.id" />
          </el-select>
          <span class="form-hint">全排列：数据集版本 × 模型版本 × 提示词版本</span>
        </el-form-item>

        <el-form-item label="模型版本" required>
          <el-select v-model="matrixForm.modelVersionIds" multiple placeholder="请选择（可多选）" style="width: 100%" collapse-tags>
            <el-option v-for="opt in modelVersionOptions" :key="opt.id" :label="opt.label" :value="opt.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="提示词版本">
          <el-select v-model="matrixForm.promptVersionIds" multiple placeholder="可选，不选则不参与排列" style="width: 100%" collapse-tags>
            <el-option v-for="opt in promptVersionOptions" :key="opt.id" :label="opt.label" :value="opt.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="样本量"><el-input-number v-model="matrixForm.sampleSize" :min="1" :max="10000" style="width: 100%" /></el-form-item>

        <el-form-item label="配置快照"><el-input v-model="matrixForm.configSnapshot" type="textarea" :rows="3" placeholder='{"param": "value"}' /></el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="createDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleCreateMatrix" :loading="creating">创建矩阵</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;
.experiments-view { height: 100% }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: $kab-space-lg; flex-wrap: wrap; gap: $kab-space-sm }
.page-header h1 { font-size: 24px; font-weight: 600; color: $kab-text-primary; margin: 0 }
.header-actions { display: flex; gap: $kab-space-sm; flex-wrap: wrap }
.search-card { margin-bottom: $kab-space-md }
.dialog-footer { display: flex; justify-content: flex-end; gap: $kab-space-sm }
.form-hint { font-size: 12px; color: $kab-text-muted; margin-left: $kab-space-sm }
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
.empty-state { padding: $kab-space-xl; text-align: center; color: $kab-text-muted }

.matrix-legend { display: flex; align-items: center; gap: $kab-space-lg; padding: $kab-space-md; background: #fafafa; border-radius: 4px; margin-top: $kab-space-md }
.legend-desc { font-size: 12px; color: $kab-text-muted }

.best-metric { font-weight: 600; color: #67c23a }
.best-icon { margin-left: 2px; color: #67c23a }
</style>