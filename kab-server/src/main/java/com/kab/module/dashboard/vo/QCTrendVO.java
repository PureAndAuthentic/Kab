package com.kab.module.dashboard.vo;

/**
 * 质检合格率趋势（按天）。
 */
public record QCTrendVO(
        String date,
        long total,
        long pass,
        double passRate
) {
}