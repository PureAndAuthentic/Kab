package com.kab.module.dashboard.controller;

import com.kab.common.api.Result;
import com.kab.module.dashboard.service.DashboardService;
import com.kab.module.dashboard.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 统计看板接口（I4 统计看板模块）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.7（看板端点、权限与错误码）。
 * <p>权限：需为项目成员；OWNER/ADMIN 看项目汇总，普通成员看个人相关指标。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "I4-统计看板", description = "项目概览、任务漏斗、标注员产能、质检趋势、周期趋势、实验指标")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "项目概览", description = "数据集/任务/审核/质检/导入导出核心计数")
    @GetMapping("/overview")
    public Result<ProjectOverviewVO> overview() {
        return Result.ok(dashboardService.getProjectOverview());
    }

    @Operation(summary = "任务漏斗", description = "PENDING → IN_PROGRESS → REVIEWING → QC_PENDING → QC_IN_PROGRESS → DELIVERED / REWORK")
    @GetMapping("/funnel")
    public Result<TaskFunnelVO> funnel() {
        return Result.ok(dashboardService.getTaskFunnel());
    }

    @Operation(summary = "标注员产能榜", description = "项目内所有 ANNOTATOR 的完成量、返修量、准确率")
    @GetMapping("/productivity")
    public Result<List<AnnotatorProductivityVO>> productivity() {
        return Result.ok(dashboardService.getAnnotatorProductivity());
    }

    @Operation(summary = "质检合格率趋势", description = "近 N 天每日质检总数/合格数/合格率")
    @GetMapping("/qc-trend")
    public Result<List<QCTrendVO>> qcTrend(
            @Parameter(description = "统计天数，默认 30 天") @RequestParam(defaultValue = "30") @Min(1) @Max(90) int days) {
        return Result.ok(dashboardService.getQCTrend(days));
    }

    @Operation(summary = "周期趋势", description = "近 N 天每日任务创建/完成/驳回/返修数")
    @GetMapping("/cycle-trend")
    public Result<List<CycleTrendVO>> cycleTrend(
            @Parameter(description = "统计天数，默认 30 天") @RequestParam(defaultValue = "30") @Min(1) @Max(90) int days) {
        return Result.ok(dashboardService.getCycleTrend(days));
    }

    @Operation(summary = "实验/版本指标", description = "实验总数/对比数、数据集版本数、模型版本数、回流次数")
    @GetMapping("/experiment-metrics")
    public Result<ExperimentMetricsVO> experimentMetrics() {
        return Result.ok(dashboardService.getExperimentMetrics());
    }
}