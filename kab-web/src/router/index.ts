import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'

// 页面组件懒加载
const LoginView = () => import('@/views/login/LoginView.vue')
const LayoutView = () => import('@/components/layout/LayoutView.vue')

// 业务页面
const DashboardView = () => import('@/views/dashboard/DashboardView.vue')
const ProjectsView = () => import('@/views/projects/ProjectsView.vue')
const TemplatesView = () => import('@/views/templates/TemplatesView.vue')
const DatasetsView = () => import('@/views/datasets/DatasetsView.vue')
const ImportView = () => import('@/views/import/ImportView.vue')
const TasksView = () => import('@/views/tasks/TasksView.vue')
const WorkbenchView = () => import('@/views/workbench/WorkbenchView.vue')
const ReviewView = () => import('@/views/review/ReviewView.vue')
const VersionsView = () => import('@/views/versions/VersionsView.vue')
const ExportsView = () => import('@/views/exports/ExportsView.vue')
const ExperimentsView = () => import('@/views/experiments/ExperimentsView.vue')
const ReflowView = () => import('@/views/reflow/ReflowView.vue')
const SettingsView = () => import('@/views/settings/SettingsView.vue')
const NotFoundView = () => import('@/views/404/NotFoundView.vue')

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: LoginView,
    meta: { public: true, layout: 'blank' },
  },
  {
    path: '/',
    component: LayoutView,
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        redirect: '/dashboard',
      },
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: DashboardView,
        meta: { title: '仪表盘', icon: 'Monitor' },
      },
      {
        path: 'projects',
        name: 'Projects',
        component: ProjectsView,
        meta: { title: '项目管理', icon: 'Folder', roles: ['OWNER', 'ADMIN'] },
      },
      {
        path: 'templates',
        name: 'Templates',
        component: TemplatesView,
        meta: { title: '模板管理', icon: 'Document', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      },
      {
        path: 'datasets',
        name: 'Datasets',
        component: DatasetsView,
        meta: { title: '数据集', icon: 'Files', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      },
      {
        path: 'import',
        name: 'Import',
        component: ImportView,
        meta: { title: '数据导入', icon: 'Upload', roles: ['OWNER', 'ADMIN'] },
      },
      {
        path: 'tasks',
        name: 'Tasks',
        component: TasksView,
        meta: { title: '任务管理', icon: 'ListCheck', roles: ['OWNER', 'ADMIN', 'ANNOTATOR', 'REVIEWER'] },
      },
      {
        path: 'workbench/:taskId?',
        name: 'Workbench',
        component: WorkbenchView,
        meta: { title: '标注工作台', icon: 'EditPen', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'], hideInMenu: true },
        props: true,
      },
      {
        path: 'review',
        name: 'Review',
        component: ReviewView,
        meta: { title: '审核中心', icon: 'Check', roles: ['OWNER', 'ADMIN', 'REVIEWER'] },
      },
      {
        path: 'versions',
        name: 'Versions',
        component: VersionsView,
        meta: { title: '版本管理', icon: 'Clock', roles: ['OWNER', 'ADMIN', 'ANNOTATOR'] },
      },
      {
        path: 'exports',
        name: 'Exports',
        component: ExportsView,
        meta: { title: '导出管理', icon: 'Download', roles: ['OWNER', 'ADMIN'] },
      },
      {
        path: 'experiments',
        name: 'Experiments',
        component: ExperimentsView,
        meta: { title: '实验管理', icon: 'Flask', roles: ['OWNER', 'ADMIN'] },
      },
      {
        path: 'reflow',
        name: 'Reflow',
        component: ReflowView,
        meta: { title: '回流测试', icon: 'Refresh', roles: ['OWNER', 'ADMIN', 'QC_INSPECTOR'] },
      },
      {
        path: 'settings',
        name: 'Settings',
        component: SettingsView,
        meta: { title: '系统设置', icon: 'Setting', roles: ['OWNER', 'ADMIN'] },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: NotFoundView,
    meta: { public: true, layout: 'blank' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior(_to, _from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    }
    return { top: 0 }
  },
})

// 全局前置守卫
router.beforeEach(async (to, _from, next) => {
  const authStore = useAuthStore()
  const projectStore = useProjectStore()

  // 公开页面直接放行
  if (to.meta.public) {
    // 如果已登录访问登录页，角色分流：标注员→Workbench，管理员/负责人→Dashboard
    if (to.name === 'Login' && authStore.isAuthenticated) {
      const isAnnotator = authStore.roles.some((r) => ['ANNOTATOR', 'REVIEWER', 'QC_INSPECTOR'].includes(r))
      const isAdmin = authStore.roles.some((r) => ['OWNER', 'ADMIN'].includes(r))
      if (isAnnotator && !isAdmin) {
        return next({ name: 'Workbench' })
      }
      return next({ name: 'Dashboard' })
    }
    return next()
  }

  // 需要认证的页面
  if (!authStore.isAuthenticated) {
    // 尝试刷新令牌
    const refreshed = await authStore.tryRefreshToken()
    if (!refreshed) {
      return next({ name: 'Login', query: { redirect: to.fullPath } })
    }
  }

  // 检查项目上下文（除登录、仪表盘、设置、项目管理、工作台外）
  // 排除无 name 的父路由（如根路径 '/'）和公开页面
  const excludedNames = ['Dashboard', 'Settings', 'Projects', 'Workbench']
  const needProject = to.name && !excludedNames.includes(to.name as string)
  if (needProject && !projectStore.currentProjectId) {
    // 尝试恢复上次项目（projectStore 会读取 localStorage 的 kab_last_project）
    const restored = await projectStore.tryRestoreLastProject()
    // 回退：使用 authStore.projects（已在 main.ts 中通过 initAuth() 从 localStorage 恢复）
    const fallbackProjects = authStore.projects
    if (!restored && fallbackProjects.length > 0) {
      // 自动选择第一个项目
      await projectStore.switchProject(fallbackProjects[0].id)
    } else if (!restored) {
      return next({ name: 'Projects' })
    }
  }

  // 角色权限检查
  const allowedRoles = to.meta.roles as string[] | undefined
  if (allowedRoles && allowedRoles.length > 0) {
    const hasRole = authStore.roles.some((r) => allowedRoles.includes(r))
    if (!hasRole) {
      return next({ name: 'Dashboard' })
    }
  }

  next()
})

export default router