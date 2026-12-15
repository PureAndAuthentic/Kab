import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { useAuthStore } from './auth'
import { authApi, type ProjectOptionVO } from '@/api/auth'

export const useProjectStore = defineStore('project', () => {
  // State
  const currentProjectId = ref<number | null>(null)
  const projects = ref<ProjectOptionVO[]>([])
  const loading = ref(false)

  // Getters
  const currentProject = computed(() =>
    projects.value.find((p) => p.id === currentProjectId.value) ?? null,
  )
  const projectCount = computed(() => projects.value.length)

  // Actions
  /** 从 authStore 同步项目列表（避免重复 API 调用，用于页面刷新时的快速恢复） */
  function syncFromAuthStore() {
    const authStore = useAuthStore()
    if (authStore.projects.length > 0 && projects.value.length === 0) {
      projects.value = authStore.projects
    }
  }

  async function initProject() {
    await fetchProjects()
  }

  async function fetchProjects() {
    loading.value = true
    try {
      projects.value = await authApi.listProjects()
    } finally {
      loading.value = false
    }
  }

  /** 从 localStorage 恢复上次选择的项目（仅设置 currentProjectId，不调用 API） */
  function restoreLastProjectFromStorage(): boolean {
    const stored = localStorage.getItem('kab_last_project')
    if (stored) {
      const projectId = Number(stored)
      currentProjectId.value = projectId
      return true
    }
    return false
  }

  async function tryRestoreLastProject(): Promise<boolean> {
    const stored = localStorage.getItem('kab_last_project')
    if (stored) {
      const projectId = Number(stored)
      // 先尝试从当前 projects 查找，找不到则允许直接切换（由 switchProject 调用 authStore 验证）
      const exists = projects.value.some((p) => p.id === projectId)
      if (exists || projects.value.length === 0) {
        await switchProject(projectId)
        return true
      }
    }
    return false
  }

  async function switchProject(projectId: number) {
    const authStore = useAuthStore()
    await authStore.switchProject(projectId)
    currentProjectId.value = projectId
    localStorage.setItem('kab_last_project', String(projectId))
  }

  function clearProject() {
    currentProjectId.value = null
    localStorage.removeItem('kab_last_project')
  }

  // 权限检查辅助
  function can(permission: string): boolean {
    const role = currentProject.value?.role
    if (!role) return false
    const adminRoles = ['OWNER', 'ADMIN']
    const permissions: Record<string, string[]> = {
      'project:manage': adminRoles,
      'template:manage': adminRoles,
      'dataset:manage': adminRoles,
      'dataset:view': ['OWNER', 'ADMIN', 'ANNOTATOR'],
      'import:manage': adminRoles,
      'task:manage': adminRoles,
      'task:annotate': ['OWNER', 'ADMIN', 'ANNOTATOR'],
      'review:manage': ['OWNER', 'ADMIN', 'REVIEWER'],
      'version:manage': adminRoles,
      'export:manage': adminRoles,
      'experiment:manage': adminRoles,
      'reflow:manage': ['OWNER', 'ADMIN', 'QC_INSPECTOR'],
      'settings:manage': adminRoles,
    }
    const allowed = permissions[permission]
    return allowed ? allowed.includes(role) : false
  }

  return {
    // State
    currentProjectId,
    projects,
    loading,
    // Getters
    currentProject,
    projectCount,
    // Actions
    initProject,
    fetchProjects,
    tryRestoreLastProject,
    restoreLastProjectFromStorage,
    switchProject,
    clearProject,
    can,
    syncFromAuthStore,
  }
})