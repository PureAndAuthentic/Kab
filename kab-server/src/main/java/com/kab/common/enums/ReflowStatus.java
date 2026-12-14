package com.kab.common.enums;

/**
 * 回流溯源状态。
 *
 * <p>设计依据：04 文档 §5.2 与 Q-API-3（{@code reflow_trace.status}，含 PAUSED 态）。
 */
public enum ReflowStatus {
    PENDING_CONFIRM,
    REFLOWING,
    PAUSED,
    DONE
}
