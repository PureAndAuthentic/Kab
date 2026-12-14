import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

/**
 * 选择集状态管理
 * 用于列表页多选、工作台当前选中对象等场景
 */
export interface SelectionItem {
  id: string | number
  type: string // 实体类型：'template' | 'dataset' | 'task' | 'annotation' | 'frame' | 'object'
  data?: Record<string, unknown> // 附加数据
}

export const useSelectionStore = defineStore('selection', () => {
  // State
  const selectedIds = ref<Set<string | number>>(new Set())
  const selectedItems = ref<Map<string | number, SelectionItem>>(new Map())
  const lastSelectedId = ref<string | number | null>(null) // Shift+Click 范围选择用
  const selectionMode = ref<'single' | 'multiple'>('multiple')

  // Getters
  const count = computed(() => selectedIds.value.size)
  const isEmpty = computed(() => selectedIds.value.size === 0)
  const hasSelection = computed(() => selectedIds.value.size > 0)
  const selectedArray = computed(() => Array.from(selectedItems.value.values()))
  const selectedIdArray = computed(() => Array.from(selectedIds.value))

  // Actions
  function setMode(mode: 'single' | 'multiple') {
    selectionMode.value = mode
    if (mode === 'single') {
      clear()
    }
  }

  function select(id: string | number, item?: SelectionItem) {
    if (selectionMode.value === 'single') {
      clear()
    }
    selectedIds.value.add(id)
    if (item) {
      selectedItems.value.set(id, item)
    }
    lastSelectedId.value = id
  }

  function deselect(id: string | number) {
    selectedIds.value.delete(id)
    selectedItems.value.delete(id)
    if (lastSelectedId.value === id) {
      lastSelectedId.value = selectedIds.value.values().next().value ?? null
    }
  }

  function toggle(id: string | number, item?: SelectionItem) {
    if (selectedIds.value.has(id)) {
      deselect(id)
    } else {
      select(id, item)
    }
  }

  function selectRange(startId: string | number, endId: string | number, allItems: SelectionItem[]) {
    if (selectionMode.value !== 'multiple') return

    const startIndex = allItems.findIndex((item) => item.id === startId)
    const endIndex = allItems.findIndex((item) => item.id === endId)

    if (startIndex === -1 || endIndex === -1) return

    const [min, max] = startIndex < endIndex ? [startIndex, endIndex] : [endIndex, startIndex]

    for (let i = min; i <= max; i++) {
      const item = allItems[i]
      select(item.id, item)
    }
  }

  function selectAll(items: SelectionItem[]) {
    clear()
    for (const item of items) {
      select(item.id, item)
    }
  }

  function clear() {
    selectedIds.value.clear()
    selectedItems.value.clear()
    lastSelectedId.value = null
  }

  function isSelected(id: string | number): boolean {
    return selectedIds.value.has(id)
  }

  function getItem(id: string | number): SelectionItem | undefined {
    return selectedItems.value.get(id)
  }

  function replaceSelection(items: SelectionItem[]) {
    clear()
    selectAll(items)
  }

  return {
    // State
    selectedIds,
    selectedItems,
    lastSelectedId,
    selectionMode,
    // Getters
    count,
    isEmpty,
    hasSelection,
    selectedArray,
    selectedIdArray,
    // Actions
    setMode,
    select,
    deselect,
    toggle,
    selectRange,
    selectAll,
    clear,
    isSelected,
    getItem,
    replaceSelection,
  }
})