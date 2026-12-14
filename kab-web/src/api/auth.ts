import apiClient, { type ApiResponse } from './client'

// 登录请求
export interface LoginRequest {
  username: string
  password: string
}

// 登录响应
export interface LoginResponse {
  accessToken: string
  // refreshToken 通过 HttpOnly Cookie 返回，不在 body 中
  user: UserInfoVO
}

// 用户信息
export interface UserInfoVO {
  id: number
  username: string
  displayName: string
  email: string
  projects: ProjectOptionVO[]
}

// 项目选项
export interface ProjectOptionVO {
  id: number
  name: string
  role: string
}

// 切换项目请求
export interface SwitchProjectRequest {
  projectId: number
}

// 切换项目响应
export interface SwitchProjectResponse {
  accessToken: string
  user: UserInfoVO
}

// 认证 API
export const authApi = {
  /** 用户名密码登录 */
  login(data: LoginRequest): Promise<LoginResponse> {
    return apiClient.post('/auth/login', data).then((res) => res.data)
  },

  /** 刷新 access token（通过 HttpOnly Cookie 发送 refresh token） */
  refresh(): Promise<{ accessToken: string }> {
    return apiClient.post('/auth/refresh').then((res) => res.data)
  },

  /** 登出 */
  logout(): Promise<void> {
    return apiClient.post('/auth/logout').then((res) => res.data)
  },

  /** 切换当前项目 */
  switchProject(data: SwitchProjectRequest): Promise<SwitchProjectResponse> {
    return apiClient.post('/auth/switch-project', data).then((res) => res.data)
  },

  /** 获取当前用户信息 */
  getMe(): Promise<UserInfoVO> {
    return apiClient.get('/auth/me').then((res) => res.data)
  },

  /** 获取用户可访问的项目列表（通过 /auth/me 获取用户信息并提取 projects） */
  listProjects(): Promise<ProjectOptionVO[]> {
    return apiClient.get('/auth/me').then((res) => res.data.projects)
  },
}

// 类型导出
export type { ApiResponse }