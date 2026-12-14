import { defineStore } from 'pinia'
import { ref } from 'vue'

/**
 * 游标分页状态管理
 * 对齐后端 PageQuery / PageResult 规范：
 * - cursor: base64url 编码的排序键+ID
 * - limit: 默认 20，最大 100
 * - 返回 PageResult { items, nextCursor, hasMore }
 */
export interface CursorState<T> {
  items: T[]
  nextCursor?: string
  hasMore: boolean
  loading: boolean
  error: Error | null
}

export const useCursorStore = defineStore('cursor', () => {
  // 通用游标状态工厂
  function createCursorState<T>() {
    return ref<CursorState<T>>({
      items: [],
      nextCursor: undefined,
      hasMore: false,
      loading: false,
      error: null,
    })
  }

  // 存储多个列表的游标状态（key 由调用方指定，如 'templates', 'datasets', 'tasks'）
  const cursorStates = ref<Record<string, CursorState<unknown>>>({})

  function getState<T>(key: string): CursorState<T> {
    if (!cursorStates.value[key]) {
      cursorStates.value[key] = createCursorState<T>().value
    }
    return cursorStates.value[key] as CursorState<T>
  }

  // Actions
  function reset(key: string) {
    cursorStates.value[key] = createCursorState().value
  }

  function setLoading(key: string, loading: boolean) {
    const state = getState(key)
    state.loading = loading
    if (loading) state.error = null
  }

  function setError(key: string, error: Error) {
    const state = getState(key)
    state.loading = false
    state.error = error
  }

  function setData<T>(key: string, items: T[], nextCursor?: string, hasMore = false, append = false) {
    const state = getState<T>(key)
    state.loading = false
    state.error = null
    if (append) {
      state.items = [...state.items, ...items]
    } else {
      state.items = items
    }
    state.nextCursor = nextCursor
    state.hasMore = hasMore
  }

  function appendData<T>(key: string, items: T[], nextCursor?: string, hasMore = false) {
    setData(key, items, nextCursor, hasMore, true)
  }

  function clearData(key: string) {
    const state = getState(key)
    state.items = []
    state.nextCursor = undefined
    state.hasMore = false
  }

  // 计算属性：获取是否有下一页
  function hasMore(key: string): boolean {
    return getState(key).hasMore
  }

  // 计算属性：获取下一页 cursor
  function nextCursor(key: string): string | undefined {
    return getState(key).nextCursor
  }

  // 计算属性：获取当前列表数据
  function items<T>(key: string): T[] {
    return getState<T>(key).items
  }

  // 计算属性：是否正在加载
  function loading(key: string): boolean {
    return getState(key).loading
  }

  return {
    // State factories
    createCursorState,
    // Actions
    reset,
    setLoading,
    setError,
    setData,
    appendData,
    clearData,
    // Getters
    getState,
    hasMore,
    nextCursor,
    items,
    loading,
  }
})