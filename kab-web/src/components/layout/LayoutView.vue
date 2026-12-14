<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import SidebarNav from './SidebarNav.vue'
import HeaderBar from './HeaderBar.vue'
import { Monitor, Fold } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const collapsed = ref(false)
const sidebarWidth = computed(() => (collapsed.value ? '64px' : '260px'))

// 导航菜单配置（与路由 meta 对齐）
const navGroups = [
  {
    label: '核心功能',
    items: [
      { name: 'Dashboard', icon: 'Monitor', title: '仪表盘' },
      { name: 'Projects', icon: 'Folder', title: '项目管理', roles: ['OWNER', 'ADMIN'] },
      { name: 'Templates', icon: 'Document', title: '模板管理', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      { name: 'Datasets', icon: 'Files', title: '数据集', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      { name: 'Import', icon: 'Upload', title: '数据导入', roles: ['OWNER', 'ADMIN'] },
    ],
  },
  {
    label: '任务与标注',
    items: [
      { name: 'Tasks', icon: 'ListCheck', title: '任务管理', roles: ['OWNER', 'ADMIN', 'ANNOTATOR', 'REVIEWER'] },
      { name: 'Workbench', icon: 'EditPen', title: '标注工作台', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      { name: 'Review', icon: 'Check', title: '审核中心', roles: ['OWNER', 'ADMIN', 'REVIEWER'], status: 'dev' },
      { name: 'Versions', icon: 'Clock', title: '版本管理', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'], status: 'beta' },
    ],
  },
  {
    label: '高级功能',
    items: [
      { name: 'Exports', icon: 'Download', title: '导出管理', roles: ['OWNER', 'ADMIN'], status: 'dev' },
      { name: 'Experiments', icon: 'Flask', title: '实验管理', roles: ['OWNER', 'ADMIN'], status: 'beta' },
      { name: 'Reflow', icon: 'Refresh', title: '回流测试', roles: ['OWNER', 'ADMIN', 'QC_INSPECTOR'], status: 'dev' },
    ],
  },
  {
    label: '系统',
    items: [
      { name: 'Settings', icon: 'Setting', title: '系统设置', roles: ['OWNER', 'ADMIN'], status: 'dev' },
    ],
  },
]

// 过滤有权限的菜单项
const filteredNavGroups = computed(() => {
  return navGroups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => !item.roles || authStore.hasAnyRole(item.roles)),
    }))
    .filter((group) => group.items.length > 0)
})

function handleMenuClick(name: string) {
  router.push({ name })
}

function toggleCollapse() {
  collapsed.value = !collapsed.value
}

function handleLogout() {
  authStore.logout()
  router.push('/login')
}
</script>

<template>
  <el-container class="layout-container">
    <el-aside :width="sidebarWidth" class="sidebar">
      <div class="sidebar-header">
        <div v-if="!collapsed" class="logo">
          <el-icon class="logo-icon"><Monitor /></el-icon>
          <span>Kab</span>
        </div>
        <el-button
          v-else
          class="logo-icon-btn"
          @click="toggleCollapse"
          :aria-label="collapsed ? '展开侧边栏' : '折叠侧边栏'"
        >
          <el-icon><Fold /></el-icon>
        </el-button>
      </div>
      <SidebarNav
        :groups="filteredNavGroups"
        :collapsed="collapsed"
        :active-name="route.name?.toString() || ''"
        @nav-click="handleMenuClick"
      />
    </el-aside>

    <el-container>
      <el-header class="header">
        <HeaderBar
          :collapsed="collapsed"
          @toggle-collapse="toggleCollapse"
          @logout="handleLogout"
        />
      </el-header>

      <el-main class="main-content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.layout-container {
  height: 100%;
  display: flex;
}

.sidebar {
  height: 100%;
  overflow-y: auto;
  transition: width $kab-transition-normal;

  .sidebar-header {
    height: $kab-header-height;
    display: flex;
    align-items: center;
    padding: 0 $kab-space-md;
    border-bottom: 1px solid $kab-border-color;

    .logo {
      display: flex;
      align-items: center;
      gap: $kab-space-sm;
      color: $kab-primary;
      font-size: 18px;
      font-weight: 700;

      .logo-icon {
        font-size: 20px;
      }
    }

    .logo-icon-btn {
      width: 32px;
      height: 32px;
      padding: 0;
    }
  }
}

.header {
  height: $kab-header-height;
  display: flex;
  align-items: center;
  padding: 0 $kab-space-lg;
  box-shadow: $kab-shadow-sm;
  z-index: $kab-z-sticky;
}

.main-content {
  padding: $kab-space-lg;
  overflow: auto;
  height: calc(100vh - #{$kab-header-height});
}
</style>