<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'
import { Fold, Expand, FolderOpened, Folder, FolderDelete, ArrowDown, Setting, ArrowRight } from '@element-plus/icons-vue'

interface Props {
  collapsed: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{
  'toggle-collapse': []
  logout: []
}>()

const router = useRouter()
const authStore = useAuthStore()
const projectStore = useProjectStore()

const projectDropdownVisible = ref(false)
const userDropdownVisible = ref(false)

function handleProjectSwitch(projectId: number) {
  projectStore.switchProject(projectId)
  projectDropdownVisible.value = false
  // 刷新当前页面数据
  router.go(0)
}

function handleLogout() {
  emit('logout')
}
</script>

<template>
  <div class="header-bar">
    <el-button
      class="collapse-btn"
      @click="$emit('toggle-collapse')"
      :aria-label="props.collapsed ? '展开侧边栏' : '折叠侧边栏'"
      circle
    >
      <el-icon>
        <Fold v-if="!props.collapsed" />
        <Expand v-else />
      </el-icon>
    </el-button>

    <div class="header-spacer" />

    <!-- 项目切换器 -->
    <el-dropdown
      trigger="click"
      v-model:visible="projectDropdownVisible"
      placement="bottom-start"
      :hide-on-click="true"
    >
      <el-button class="project-selector" :disabled="projectStore.projects.length === 0">
        <el-icon class="project-icon"><FolderOpened /></el-icon>
        <span v-if="projectStore.currentProject" class="project-name">
          {{ projectStore.currentProject.name }}
        </span>
        <span v-else class="project-name placeholder">选择项目</span>
        <el-icon class="arrow"><ArrowDown /></el-icon>
      </el-button>
      <template #dropdown>
        <el-menu>
          <el-menu-item
            v-for="project in projectStore.projects"
            :key="project.id"
            :disabled="project.id === projectStore.currentProjectId"
            @click="handleProjectSwitch(project.id)"
          >
            <el-icon><Folder /></el-icon>
            <span>{{ project.name }}</span>
            <el-tag :type="project.role === 'OWNER' ? 'success' : project.role === 'ADMIN' ? 'primary' : 'info'"
              >{{ project.role }}</el-tag
            >
          </el-menu-item>
          <el-menu-item disabled v-if="projectStore.projects.length === 0">
            <el-icon><FolderDelete /></el-icon>
            <span>暂无项目</span>
          </el-menu-item>
        </el-menu>
      </template>
    </el-dropdown>

    <!-- 用户菜单 -->
    <el-dropdown
      trigger="click"
      v-model:visible="userDropdownVisible"
      placement="bottom-end"
      :hide-on-click="true"
    >
      <el-button class="user-avatar">
        <el-avatar :size="32" :src="authStore.user?.email ? `https://ui-avatars.com/api/?name=${encodeURIComponent(authStore.user.displayName)}&background=4f46e5&color=fff` : ''">
          {{ authStore.user?.displayName?.charAt(0)?.toUpperCase() || 'U' }}
        </el-avatar>
      </el-button>
      <template #dropdown>
        <el-menu>
          <el-menu-item disabled class="user-info">
            <div class="user-name">{{ authStore.user?.displayName }}</div>
            <div class="user-email">{{ authStore.user?.username }}</div>
          </el-menu-item>
          <el-divider />
          <el-menu-item @click="router.push('/settings')">
            <el-icon><Setting /></el-icon>
            <span>设置</span>
          </el-menu-item>
          <el-divider />
          <el-menu-item @click="handleLogout">
            <el-icon><ArrowRight /></el-icon>
            <span>退出登录</span>
          </el-menu-item>
        </el-menu>
      </template>
    </el-dropdown>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.header-bar {
  display: flex;
  align-items: center;
  gap: $kab-space-md;
  height: 100%;
}

.collapse-btn {
  width: 36px;
  height: 36px;
  padding: 0;
}

.header-spacer {
  flex: 1;
}

.project-selector {
  display: flex;
  align-items: center;
  gap: $kab-space-xs;
  padding: 0 $kab-space-md;
  height: 36px;
  min-width: 180px;
  background: $kab-bg-primary;
  border: 1px solid $kab-border-color;

  .project-icon {
    color: $kab-primary;
  }

  .project-name {
    flex: 1;
    text-align: left;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;

    &.placeholder {
      color: $kab-text-disabled;
    }
  }

  .arrow {
    font-size: 12px;
    color: $kab-text-muted;
  }
}

.user-avatar {
  padding: 0;
}

.user-info {
  padding: $kab-space-sm $kab-space-md !important;

  .user-name {
    font-weight: 600;
    color: $kab-text-primary;
  }

  .user-email {
    font-size: 12px;
    color: $kab-text-muted;
    margin-top: 2px;
  }
}
</style>