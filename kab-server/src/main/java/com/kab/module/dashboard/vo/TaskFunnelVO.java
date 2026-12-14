package com.kab.module.dashboard.vo;

/**
 * 任务漏斗（各状态计数）。
 */
public record TaskFunnelVO(
        long pending,
        long inProgress,
        long reviewing,
        long qcPending,
        long qcInProgress,
        long delivered,
        long rework
) {
}