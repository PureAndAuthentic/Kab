<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useCursorStore } from '@/stores/cursor'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, DArrowRight, Document } from '@element-plus/icons-vue'

const cursorStore = useCursorStore()
const CURSOR_KEY = 'templates'

const searchQuery = ref('')
const loading = ref(false)
const dialogVisible = ref(false)
const editingTemplate = ref<Template | null>(null)

interface Template {
  id: number
  name: string
  version: string
  category: string
  description: string
  status: string
  fieldCount: number
  createdAt: string
}

const columns = [
  { prop: 'name', label: '模板名称', minWidth: '180' },
  { prop: 'version', label: '版本', width: '100' },
  { prop: 'category', label: '分类', width: '140' },
  { prop: 'fieldCount', label: '字段数', width: '100' },
  { prop: 'status', label: '状态', width: '120' },
  { prop: 'createdAt', label: '创建时间', width: '180' },
  { prop: 'actions', label: '操作', width: '220', fixed: 'right' as const },
]

async function fetchTemplates(append = false) {
  loading.value = true
  try {
    // TODO: 接入真实 API
    const mockData: Template[] = [
      { id: 1, name: '点云3D检测框', version: 'v1.2.0', category: '3D检测', description: '标准KITTI格式3D框标注', status: 'PUBLISHED', fieldCount: 12, createdAt: '2024-01-10' },
      { id: 2, name: '2D目标检测', version: 'v2.0.1', category: '2D检测', description: 'COCO格式矩形框+关键点', status: 'PUBLISHED', fieldCount: 8, createdAt: '2024-02-15' },
      { id: 3, name: '语义分割', version: 'v1.0.0', category: '分割', description: '像素级语义分割标注', status: 'DRAFT', fieldCount: 15, createdAt: '2024-03-01' },
      { id: 4, name: '实例分割', version: 'v1.1.0', category: '分割', description: '实例级分割+属性', status: 'PUBLISHED', fieldCount: 10, createdAt: '2024-03-10' },
    ]
    cursorStore.setData(CURSOR_KEY, mockData, undefined, false, append)
  } catch (error) {
    cursorStore.setError(CURSOR_KEY, error as Error)
    ElMessage.error('加载模板列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  cursorStore.reset(CURSOR_KEY)
  fetchTemplates()
}

function handleLoadMore() {
  fetchTemplates(true)
}

function openCreateDialog() {
  editingTemplate.value = null
  dialogVisible.value = true
}

function openEditDialog(template: Template) {
  editingTemplate.value = { ...template }
  dialogVisible.value = true
}

async function handleSave() {
  ElMessage.success(editingTemplate.value ? '更新成功' : '创建成功')
  dialogVisible.value = false
  cursorStore.reset(CURSOR_KEY)
  fetchTemplates()
}

function handleDelete(template: Template) {
  ElMessageBox.confirm(`确定要删除模板「${template.name}」吗？`, '提示', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(() => {
      ElMessage.success('删除成功')
      cursorStore.reset(CURSOR_KEY)
      fetchTemplates()
    })
    .catch(() => {})
}

function handleDuplicate(_template: Template) {
  ElMessage.success('已复制，可在草稿中编辑')
}

function getStatusTagType(status: string) {
  const map: Record<string, 'success' | 'warning' | 'info' | 'danger'> = {
    PUBLISHED: 'success',
    DRAFT: 'warning',
    DEPRECATED: 'danger',
    ARCHIVED: 'info',
  }
  return map[status] || 'info'
}

function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    PUBLISHED: '已发布',
    DRAFT: '草稿',
    DEPRECATED: '已废弃',
    ARCHIVED: '已归档',
  }
  return map[status] || status
}

onMounted(() => {
  fetchTemplates()
})
</script>

<template>
  <div class="templates-view">
    <div class="page-header">
      <h1>模板管理</h1>
      <el-button type="primary" @click="openCreateDialog">
        <el-icon><Plus /></el-icon>
        新建模板
      </el-button>
    </div>

    <el-card class="search-card">
      <el-form :inline="true" size="small">
        <el-form-item label="搜索">
          <el-input
            v-model="searchQuery"
            placeholder="模板名称/分类"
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
      <div v-if="!loading && cursorStore.items(CURSOR_KEY).length === 0" class="empty-state">
        <el-empty :image-size="120" description="暂无模板">
          <template #image>
            <el-icon class="empty-icon"><Document /></el-icon>
          </template>
          <template #default>
            <el-button type="primary" @click="openCreateDialog"><el-icon><Plus /></el-icon> 创建第一个模板</el-button>
          </template>
        </el-empty>
      </div>
      <el-table v-else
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
            <el-button size="small" link @click="handleDuplicate(scope.row)">复制</el-button>
            <el-divider direction="vertical" />
            <el-button size="small" link :danger="true" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="cursorStore.hasMore(CURSOR_KEY)" class="load-more" @click="handleLoadMore">
        <el-button :loading="loading" circle><el-icon><DArrowRight /></el-icon></el-button>
        <span>加载更多</span>
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingTemplate ? '编辑模板' : '新建模板'" width="600px" destroy-on-close>
      <el-form :model="editingTemplate || {}" label-width="100px">
        <el-form-item label="模板名称" required>
          <el-input v-model="editingTemplate!.name" placeholder="请输入模板名称" />
        </el-form-item>
        <el-form-item label="版本号">
          <el-input v-model="editingTemplate!.version" placeholder="如 v1.0.0" />
        </el-form-item>
        <el-form-item label="分类" required>
          <el-select v-model="editingTemplate!.category" placeholder="请选择分类" style="width: 100%">
            <el-option label="3D检测" value="3D检测" />
            <el-option label="2D检测" value="2D检测" />
            <el-option label="分割" value="分割" />
            <el-option label="分类" value="分类" />
            <el-option label="关键点" value="关键点" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editingTemplate!.description" type="textarea" placeholder="请输入描述" :rows="3" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editingTemplate!.status" placeholder="请选择状态" style="width: 100%">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已废弃" value="DEPRECATED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSave" :loading="loading">{{ editingTemplate ? '保存' : '创建' }}</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.templates-view { height: 100%; }

.page-header {
  display: flex; align-items: center; justify-content: space-between;
  margin-bottom: $kab-space-lg;
  h1 { font-size: 24px; font-weight: 600; color: $kab-text-primary; margin: 0; }
}

.search-card { margin-bottom: $kab-space-md; }

.load-more {
  display: flex; align-items: center; justify-content: center; gap: $kab-space-sm;
  padding: $kab-space-md; color: $kab-text-muted; cursor: pointer;
  &:hover { color: $kab-text-secondary; }
}

.dialog-footer { display: flex; justify-content: flex-end; gap: $kab-space-sm; }

.empty-state {
  padding: $kab-space-xl;
  text-align: center;
}

.empty-icon {
  font-size: 48px;
  color: $kab-text-muted;
}
</style>