<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, DArrowRight, FolderDelete } from '@element-plus/icons-vue'

const cursorStore = useCursorStore()

const CURSOR_KEY = 'projects'

const searchQuery = ref('')
const loading = ref(false)
const dialogVisible = ref(false)
const editingProject = ref<Project | null>(null)

interface Project {
  id: number
  name: string
  description: string
  status: string
  memberCount: number
  createdAt: string
  updatedAt: string
}

const columns = [
  { prop: 'name', label: '项目名称', minWidth: '200' },
  { prop: 'description', label: '描述', minWidth: '200', showOverflowTooltip: true },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'memberCount', label: '成员数', width: '100' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '200', fixed: 'right' as const },
]

async function fetchProjects(append = false) {
  loading.value = true
  try {
    // TODO: 接入真实 API
    // const res = await apiClient.get('/projects', { params: { cursor: append ? cursorStore.nextCursor(CURSOR_KEY) : undefined, limit: 20, q: searchQuery.value } })
    // cursorStore.setData(CURSOR_KEY, res.items, res.nextCursor, res.hasMore, append)

    // 模拟数据
    const mockData: Project[] = [
      { id: 1, name: '默认项目', description: '系统初始化项目', status: 'ACTIVE', memberCount: 3, createdAt: '2024-01-15', updatedAt: '2024-01-20' },
      { id: 2, name: '自动驾驶感知标注', description: '点云+图像融合标注项目', status: 'ACTIVE', memberCount: 12, createdAt: '2024-02-01', updatedAt: '2024-03-10' },
      { id: 3, name: '机器人抓取数据集', description: '多视角RGBD标注', status: 'ARCHIVED', memberCount: 5, createdAt: '2024-03-01', updatedAt: '2024-03-15' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载项目列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  cursorStore.reset(CURSOR_KEY)
  fetchProjects()
}

function handleLoadMore() {
  fetchProjects(true)
}

function openCreateDialog() {
  editingProject.value = null
  dialogVisible.value = true
}

function openEditDialog(project: Project) {
  editingProject.value = { ...project }
  dialogVisible.value = true
}

async function handleSave() {
  // TODO: 调用创建/更新 API
  ElMessage.success(editingProject.value ? '更新成功' : '创建成功')
  dialogVisible.value = false
  cursorStore.reset(CURSOR_KEY)
  fetchProjects()
}

function handleDelete(project: Project) {
  ElMessageBox.confirm(`确定要删除项目「${project.name}」吗？`, '提示', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      // TODO: 调用删除 API
      ElMessage.success('删除成功')
      cursorStore.reset(CURSOR_KEY)
      fetchProjects()
    })
    .catch(() => {})
}

function getStatusTagType(status: string) {
  return status === 'ACTIVE' ? 'success' : 'info'
}

function getStatusLabel(status: string) {
  return status === 'ACTIVE' ? '活跃' : '已归档'
}

onMounted(() => {
  fetchProjects()
})
</script>

<template>
  <div class="projects-view">
    <div class="page-header">
      <h1>项目管理</h1>
      <el-button type="primary" @click="openCreateDialog">
        <el-icon><Plus /></el-icon>
        新建项目
      </el-button>
    </div>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索">
          <el-input
            v-model="searchQuery"
            placeholder="项目名称/描述"
            clearable
            @keyup.enter="handleSearch"
            style="width: 300px"
          />
        </el-form-item>
        <el-form-item>
          <el-button @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="searchQuery = ''; handleSearch()">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <el-table
        :data="cursorStore.items(CURSOR_KEY)"
        :loading="loading"
        border
        stripe
        @scroll="handleLoadMore"
      >
        <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop" :label="col.label" :min-width="col.minWidth" :width="col.width" :fixed="col.fixed">
          <template #default="scope" v-if="col.prop === 'status'">
            <el-tag :type="getStatusTagType(scope.row.status)" effect="plain">{{ getStatusLabel(scope.row.status) }}</el-tag>
          </template>
          <template #default="scope" v-if="col.prop === 'actions'">
            <el-button size="small" link type="primary" @click="openEditDialog(scope.row)">编辑</el-button>
            <el-divider direction="vertical" />
            <el-button size="small" link :danger="true" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore">
        <el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button>
        <span>加载更多</span>
      </div>

      <div v-else-if="!loading && cursorStore.items(CURSOR_KEY).length === 0" class="empty-state">
        <el-icon><FolderDelete /></el-icon>
        <p>暂无项目</p>
        <el-button type="primary" @click="openCreateDialog">创建第一个项目</el-button>
      </div>
    </el-card>

    <!-- 新建/编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="editingProject ? '编辑项目' : '新建项目'" width="520px" destroy-on-close>
      <el-form :model="editingProject || {}" label-width="80px">
        <el-form-item label="项目名称" required>
          <el-input v-model="editingProject!.name" placeholder="请输入项目名称" />
        </el-form-item>
        <el-form-item label="项目描述">
          <el-input v-model="editingProject!.description" type="textarea" placeholder="请输入项目描述" :rows="3" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editingProject!.status" placeholder="请选择状态" style="width: 100%">
            <el-option label="活跃" value="ACTIVE" />
            <el-option label="已归档" value="ARCHIVED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSave" :loading="loading">{{ editingProject ? '保存' : '创建' }}</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.projects-view {
  height: 100%;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: $kab-space-lg;

  h1 {
    font-size: 24px;
    font-weight: 600;
    color: $kab-text-primary;
    margin: 0;
  }
}

.search-card {
  margin-bottom: $kab-space-md;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: $kab-space-2xl;
  color: $kab-text-muted;

  .el-icon {
    font-size: 48px;
    margin-bottom: $kab-space-md;
    opacity: 0.5;
  }

  p {
    margin: 0 0 $kab-space-md;
  }
}

.load-more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: $kab-space-sm;
  padding: $kab-space-md;
  color: $kab-text-muted;
  cursor: pointer;

  &:hover {
    color: $kab-text-secondary;
  }
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: $kab-space-sm;
}
</style>