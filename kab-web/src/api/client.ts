import axios, { type AxiosInstance, type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

// 响应数据结构（与后端 Result<T> 对齐）
export interface ApiResponse<T = unknown> {
  code: number
  msg: string
  data: T
  traceId?: string
  errors?: Array<{ field: string; reason: string }>
}

// 请求配置扩展
interface CustomRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

// 生成 UUID（兼容不支持 crypto.randomUUID 的环境）
function generateUUID(): string {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID()
  }
  // 兼容性回退：RFC 4122 v4 UUID
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0
    const v = c === 'x' ? r : (r & 0x3) | 0x8
    return v.toString(16)
  })
}

// 创建 axios 实例
const apiClient: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
  },
  withCredentials: true, // 支持 HttpOnly Cookie
})

// 判断是否为合法 JWT 格式（至少包含两个点）
function isValidJwt(token: unknown): token is string {
  return typeof token === 'string' && token.split('.').length === 3
}

// 请求拦截器：注入 accessToken（优先 Pinia store，兜底 localStorage，强校验格式）
apiClient.interceptors.request.use(
  (config: CustomRequestConfig) => {
    let token: string | null = null
    let authStore: ReturnType<typeof useAuthStore> | null = null
    try {
      authStore = useAuthStore()
      token = authStore.accessToken
    } catch {
      // Pinia 未就绪或实例异常
    }
    // 校验 store 中的 token
    if (!isValidJwt(token)) {
      token = null  // 关键：无效则重置，防止旧值污染后续判断
      // 同步清理 store 中的脏数据
      if (authStore && authStore.accessToken) {
        try { authStore.accessToken = null } catch {}
      }
      // 兜底：读 localStorage 并强校验
      const stored = localStorage.getItem('kab_auth')
      if (stored) {
        try {
          const parsed = JSON.parse(stored)
          if (isValidJwt(parsed.accessToken)) {
            token = parsed.accessToken
            // 同步回 store（异步无阻塞）
            if (authStore) {
              try { authStore.accessToken = token } catch {}
            }
          } else {
            // 无效缓存，清理
            localStorage.removeItem('kab_auth')
          }
        } catch {
          localStorage.removeItem('kab_auth')
        }
      }
    }
    // 最终校验：仅合法 JWT 才注入
    if (isValidJwt(token)) {
      config.headers.Authorization = `Bearer ${token}`
    }
    // 追踪 ID
    config.headers['X-Trace-Id'] = generateUUID()
    return config
  },
  (error) => Promise.reject(error),
)

// 响应拦截器：统一解包 Result<T>、处理 401 刷新、错误提示
let isRefreshing = false
let pendingRequests: Array<(token: string) => void> = []

const processQueue = (token: string, _error?: Error | null) => {
  pendingRequests.forEach((callback) => callback(token))
  pendingRequests = []
}

apiClient.interceptors.response.use(
  (response) => {
    const res = response.data as ApiResponse
    // 后端约定：code === 0 为成功
    if (res.code === 0) {
      // 返回修改后的 response，保持 AxiosResponse 类型
      return { ...response, data: res.data } as typeof response
    }

    // 业务错误码处理
    const errorMsg = res.msg || '请求失败'
    // 不在这里弹 toast，由调用方决定是否显示
    const error = new Error(errorMsg) as Error & { code: number; errors?: ApiResponse['errors'] }
    error.code = res.code
    error.errors = res.errors
    return Promise.reject(error)
  },
  async (error: AxiosError<ApiResponse>) => {
    const originalRequest = error.config as CustomRequestConfig

    // 网络错误
    if (!error.response) {
      ElMessage.error('网络连接失败，请检查服务状态')
      return Promise.reject(error)
    }

    const { status, data } = error.response

    // 401 未认证 - 尝试静默刷新
    if (status === 401 && !originalRequest._retry) {
      if (isRefreshing) {
        // 正在刷新，排队等待
        return new Promise((resolve) => {
          pendingRequests.push((token) => {
            originalRequest.headers.Authorization = `Bearer ${token}`
            resolve(apiClient(originalRequest))
          })
        })
      }

      originalRequest._retry = true
      isRefreshing = true

      const authStore = useAuthStore()

      try {
        const newToken = await authStore.refreshAccessToken()
        processQueue(newToken)
        originalRequest.headers.Authorization = `Bearer ${newToken}`
        return apiClient(originalRequest)
      } catch (refreshError) {
        processQueue('', refreshError as Error)
        authStore.logout()
        ElMessageBox.alert('登录已过期，请重新登录', '提示', {
          confirmButtonText: '去登录',
          callback: () => {
            window.location.href = '/login'
          },
        })
        return Promise.reject(refreshError)
      } finally {
        isRefreshing = false
      }
    }

    // 403 权限不足
    if (status === 403) {
      ElMessage.error(data?.msg || '权限不足，无法访问该资源')
      return Promise.reject(error)
    }

    // 404
    if (status === 404) {
      ElMessage.error('请求的资源不存在')
      return Promise.reject(error)
    }

    // 429 限流
    if (status === 429) {
      ElMessage.error('请求过于频繁，请稍后再试')
      return Promise.reject(error)
    }

    // 5xx 服务端错误
    if (status >= 500) {
      ElMessage.error(data?.msg || '服务器内部错误，请稍后重试')
      return Promise.reject(error)
    }

    // 其他业务错误，保留原始错误供调用方处理
    const err = new Error(data?.msg || '请求失败') as Error & { code: number; errors?: ApiResponse['errors'] }
    err.code = data?.code ?? status
    err.errors = data?.errors
    return Promise.reject(err)
  },
)

export default apiClient

// 导出通用请求方法（可选）
export const request = {
  get: <T>(url: string, params?: object) => apiClient.get<T>(url, { params }),
  post: <T>(url: string, data?: object) => apiClient.post<T>(url, data),
  put: <T>(url: string, data?: object) => apiClient.put<T>(url, data),
  patch: <T>(url: string, data?: object) => apiClient.patch<T>(url, data),
  delete: <T>(url: string, params?: object) => apiClient.delete<T>(url, { params }),
}