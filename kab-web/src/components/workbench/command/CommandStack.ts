/**
 * 命令栈 - 支持撤销/重做
 * 设计依据：原型 workbench.html 命令历史面板
 */

export interface Command {
  execute(): void
  undo(): void
  description?: string
}

export interface CommandStackOptions {
  maxSize?: number
}

export class CommandStack {
  private undoStack: Command[] = []
  private redoStack: Command[] = []
  private maxSize: number
  private listeners: Set<(canUndo: boolean, canRedo: boolean) => void> = new Set()

  constructor(options: CommandStackOptions = {}) {
    this.maxSize = options.maxSize ?? 100
  }

  /** 执行命令并记录 */
  execute(command: Command): void {
    command.execute()
    this.undoStack.push(command)
    this.redoStack = [] // 新命令清空重做栈

    // 限制栈大小
    if (this.undoStack.length > this.maxSize) {
      this.undoStack.shift()
    }

    this.notify()
  }

  /** 撤销 */
  undo(): boolean {
    const command = this.undoStack.pop()
    if (!command) return false

    command.undo()
    this.redoStack.push(command)
    this.notify()
    return true
  }

  /** 重做 */
  redo(): boolean {
    const command = this.redoStack.pop()
    if (!command) return false

    command.execute()
    this.undoStack.push(command)
    this.notify()
    return true
  }

  /** 是否可撤销 */
  canUndo(): boolean {
    return this.undoStack.length > 0
  }

  /** 是否可重做 */
  canRedo(): boolean {
    return this.redoStack.length > 0
  }

  /** 获取撤销栈描述 */
  getUndoDescription(): string | undefined {
    return this.undoStack[this.undoStack.length - 1]?.description
  }

  /** 获取重做栈描述 */
  getRedoDescription(): string | undefined {
    return this.redoStack[this.redoStack.length - 1]?.description
  }

  /** 清空栈 */
  clear(): void {
    this.undoStack = []
    this.redoStack = []
    this.notify()
  }

  /** 订阅状态变化 */
  subscribe(listener: (canUndo: boolean, canRedo: boolean) => void): () => void {
    this.listeners.add(listener)
    return () => this.listeners.delete(listener)
  }

  private notify(): void {
    const canUndo = this.canUndo()
    const canRedo = this.canRedo()
    this.listeners.forEach((l) => l(canUndo, canRedo))
  }

  /** 获取栈快照（用于调试/持久化） */
  snapshot(): { undoCount: number; redoCount: number; undoDescriptions: string[]; redoDescriptions: string[] } {
    return {
      undoCount: this.undoStack.length,
      redoCount: this.redoStack.length,
      undoDescriptions: this.undoStack.map((c) => c.description ?? '未命名命令'),
      redoDescriptions: this.redoStack.map((c) => c.description ?? '未命名命令'),
    }
  }
}

// 常用命令工厂
export const CommandFactory = {
  /** 创建对象命令 */
  createObject(object: any, addFn: (obj: any) => void, removeFn: (id: string) => void): Command {
    return {
      description: `创建 ${object.label}`,
      execute: () => addFn(object),
      undo: () => removeFn(object.id),
    }
  },

  /** 更新对象命令 */
  updateObject(
    id: string,
    newProps: Record<string, any>,
    getCurrentProps: () => Record<string, any>,
    applyProps: (props: Record<string, any>) => void,
  ): Command {
    const oldProps = getCurrentProps()
    return {
      description: `修改 ${id}`,
      execute: () => applyProps(newProps),
      undo: () => applyProps(oldProps),
    }
  },

  /** 删除对象命令 */
  deleteObject(object: any, removeFn: (id: string) => void, restoreFn: (obj: any) => void): Command {
    return {
      description: `删除 ${object.label}`,
      execute: () => removeFn(object.id),
      undo: () => restoreFn(object),
    }
  },

  /** 批量命令 */
  batch(commands: Command[], description: string): Command {
    return {
      description,
      execute: () => commands.forEach((c) => c.execute()),
      undo: () => commands.reverse().forEach((c) => c.undo()),
    }
  },
}