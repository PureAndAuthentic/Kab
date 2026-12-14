package com.kab.common.enums;

/**
 * 导入任务阶段状态（异步 6 阶段管道的阶段推进）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md {@code import_task.status}、
 * docs/design/02.整体架构设计.md §2.3（导入解析 6 阶段管道）。
 */
public enum ImportTaskStatus {
    PENDING,
    MANIFEST_CHECK,
    CALIBRATION,
    ALIGNMENT,
    POINTCLOUD_CONVERT,
    METADATA_WRITE,
    SPLIT_ASSIGN,
    DONE,
    FAILED,
    PARTIAL_FAILED
}
