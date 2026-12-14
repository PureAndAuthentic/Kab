package com.kab.common.enums;

/**
 * 任务优先级。
 *
 * <p>设计依据：docs/design/03.数据库设计.md {@code task.priority}（P0/P1/P2），
 * 任务池排序固定为 {@code priority DESC, waiting_since ASC, id ASC}（对齐索引 idx_pool_cursor）。
 */
public enum TaskPriority {
    P0,
    P1,
    P2
}
