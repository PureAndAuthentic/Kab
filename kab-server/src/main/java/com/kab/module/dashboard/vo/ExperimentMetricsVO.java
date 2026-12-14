package com.kab.module.dashboard.vo;

/**
 * 实验/版本指标。
 */
public record ExperimentMetricsVO(
        long experimentTotal,
        long experimentCompared,
        long datasetVersionCount,
        long modelVersionCount,
        long reflowCount
) {
}