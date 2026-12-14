package com.kab.module.dashboard.vo;

/**
 * 周期趋势（按天：创建/完成/驳回/返修）。
 */
public record CycleTrendVO(
        String date,
        long created,
        long completed,
        long rejected,
        long rework
) {
}