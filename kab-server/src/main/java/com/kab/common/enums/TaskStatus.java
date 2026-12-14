package com.kab.common.enums;

/**
 * 任务状态机取值。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §5.2（状态机 → 接口对照）、
 * docs/design/03.数据库设计.md {@code task.status}。
 */
public enum TaskStatus {
    /** 待领取（任务池可见） */
    PENDING,
    /** 标注中（租约持有中） */
    IN_PROGRESS,
    /** 待审核 */
    REVIEWING,
    /** 待质检 */
    QC_PENDING,
    /** 质检中 */
    QC_IN_PROGRESS,
    /** 已交付 */
    DELIVERED,
    /** 被打回重做 */
    REWORK
}
