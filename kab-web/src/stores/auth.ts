import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import apiClient from '@/api/client'
import { authApi, type LoginRequest, type UserInfoVO, type ProjectOptionVO } from '@/api/auth'

export const useAuthStore = defineStore('auth', () => {
  // State
  const accessToken = ref<string | null>(null)
  const user = ref<UserInfoVO | null>(null)
  const projects = ref<ProjectOptionVO[]>([])
  const lastProjectId = ref<number | null>(null)

  // Getters
  const isAuthenticated = computed(() => !!accessToken.value)
  const roles = computed(() => user.value?.projects.map((p) => p.role) ?? [])
  const currentProjectRole = computed(() => {
    if (!user.value || !lastProjectId.value) return null
    const p = user.value.projects.find((proj) => proj.id === lastProjectId.value)
    return p?.role ?? null
  })
  const isProjectAdmin = computed(() => ['OWNER', 'ADMIN'].includes(currentProjectRole.value ?? ''))

  // 内部：同步设置 axios 默认 Authorization 头，确保后续请求必带 token
  function applyAuthHeader(token: string | null) {
    if (token) {
      apiClient.defaults.headers.common.Authorization = `Bearer ${token}`
    } else {
      delete apiClient.defaults.headers.common.Authorization
    }
  }

  // Actions
  function setAuth(token: string, userInfo: UserInfoVO, projectList: ProjectOptionVO[]) {
    accessToken.value = token
    user.value = userInfo
    projects.value = projectList
    applyAuthHeader(token)
    persist()
  }

  function clearAuth() {
    accessToken.value = null
    user.value = null
    projects.value = []
    lastProjectId.value = null
    applyAuthHeader(null)
    localStorage.removeItem('kab_auth')
    localStorage.removeItem('kab_last_project')
  }

  function persist() {
    localStorage.setItem(
      'kab_auth',
      JSON.stringify({
        accessToken: accessToken.value,
        user: user.value,
        projects: projects.value,
      }),
    )
    if (lastProjectId.value) {
      localStorage.setItem('kab_last_project', String(lastProjectId.value))
    }
  }

  function restore() {
    const stored = localStorage.getItem('kab_auth')
    if (stored) {
      try {
        const data = JSON.parse(stored)
        accessToken.value = data.accessToken
        user.value = data.user
        projects.value = data.projects
        applyAuthHeader(data.accessToken)
      } catch {
        clearAuth()
      }
    }
    const lastProj = localStorage.getItem('kab_last_project')
    if (lastProj) {
      lastProjectId.value = Number(lastProj)
    }
  }

  async function login(credentials: LoginRequest) {
    const { accessToken: token, user: userInfo } = await authApi.login(credentials)
    // 先写入 token，确保后续请求的 interceptor 能读到 Authorization
    setAuth(token, userInfo, [])
    const projectList = await authApi.listProjects()
    // 更新完整项目列表
    setAuth(token, userInfo, projectList)
    // 恢复上次项目或选择第一个
    if (lastProjectId.value && projectList.some((p) => p.id === lastProjectId.value)) {
      await switchProject(lastProjectId.value)
    } else if (projectList.length > 0) {
      await switchProject(projectList[0].id)
    }
  }

  async function tryRefreshToken(): Promise<boolean> {
    if (!accessToken.value) return false
    try {
      const { accessToken: newToken } = await authApi.refresh()
      accessToken.value = newToken
      applyAuthHeader(newToken)
      persist()
      return true
    } catch {
      clearAuth()
      return false
    }
  }

  async function refreshAccessToken(): Promise<string> {
    const { accessToken: newToken } = await authApi.refresh()
    accessToken.value = newToken
    applyAuthHeader(newToken)
    persist()
    return newToken
  }

  async function logout() {
    try {
      await authApi.logout()
    } finally {
      clearAuth()
    }
  }

  async function switchProject(projectId: number) {
    const { accessToken: newToken, user: updatedUser } = await authApi.switchProject({ projectId })
    accessToken.value = newToken
    user.value = updatedUser
    lastProjectId.value = projectId
    applyAuthHeader(newToken)
    persist()
  }

  async function fetchProjects() {
    projects.value = await authApi.listProjects()
    if (user.value) {
      user.value.projects = projects.value
    }
    persist()
  }

  async function initAuth() {
    restore()
    // 修复：恢复 token 后如果 projects 为空，主动拉取项目列表（防止登录流程中存入空数组导致刷新重定向）
    if (accessToken.value && projects.value.length === 0) {
      try {
        const projectList = await authApi.listProjects()
        projects.value = projectList
        if (user.value) {
          user.value.projects = projectList
        }
        persist()
      } catch {
        // 静默失败，保持 projects 为空，路由守卫会引导至 Projects 页面
      }
    }
  }

  function hasRole(role: string): boolean {
    return roles.value.includes(role)
  }

  function hasAnyRole(rolesList: string[]): boolean {
    return roles.value.some((r) => rolesList.includes(r))
  }

  return {
    // State
    accessToken,
    user,
    projects,
    lastProjectId,
    // Getters
    isAuthenticated,
    roles,
    currentProjectRole,
    isProjectAdmin,
    // Actions
    setAuth,
    clearAuth,
    login,
    tryRefreshToken,
    refreshAccessToken,
    logout,
    switchProject,
    fetchProjects,
    initAuth,
    hasRole,
    hasAnyRole,
  }
})