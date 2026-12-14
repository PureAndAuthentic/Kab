package com.kab.common.enums;

/** 导出任务状态。设计依据：04 文档 §5.2（{@code export_task.status}，EXPIRED 由 Job 置位）。 */
public enum ExportTaskStatus {
    PENDING,
    PROCESSING,
    DONE,
    FAILED,
    EXPIRED
}
