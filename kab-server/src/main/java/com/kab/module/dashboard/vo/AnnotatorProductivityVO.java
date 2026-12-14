package com.kab.module.dashboard.vo;

/**
 * 标注员产能。
 */
public record AnnotatorProductivityVO(
        Long userId,
        String userName,
        long completedTasks,
        long reworkTasks,
        double avgDurationHours,
        double accuracy
) {
}