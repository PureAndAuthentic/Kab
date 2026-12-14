package com.kab.module.version.controller;

import com.kab.common.api.PageResult;
import com.kab.common.api.Result;
import com.kab.module.version.dto.ExperimentCreateDTO;
import com.kab.module.version.service.ExperimentService;
import com.kab.module.version.service.LineageService;
import com.kab.module.version.vo.ExperimentMatrixVO;
import com.kab.module.version.vo.ExperimentVO;
import com.kab.module.version.vo.VersionTraceVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 消融实验控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.11
 */
@Tag(name = "Experiments", description = "消融实验")
@RestController
@RequestMapping("/api/v1/experiments")
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService experimentService;
    private final LineageService lineageService;

    /**
     * 创建实验矩阵（全排列）。
     */
    @Operation(summary = "创建实验矩阵（全排列：数据集版本 × 模型版本 × 提示词版本）")
    @PostMapping
    public Result<Map<String, Object>> createExperiments(@Valid @RequestBody ExperimentCreateDTO dto) {
        return Result.ok(experimentService.createExperiments(dto));
    }

    /**
     * 实验列表。
     */
    @Operation(summary = "实验列表")
    @GetMapping
    public Result<PageResult<ExperimentVO>> listExperiments(
            @Parameter(description = "消融分组") @RequestParam(required = false) String ablationGroup,
            @Parameter(description = "状态筛选") @RequestParam(required = false) String status,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        return Result.ok(experimentService.listExperiments(ablationGroup, status, cursor, limit));
    }

    /**
     * 实验详情。
     */
    @Operation(summary = "实验详情")
    @GetMapping("/{id}")
    public Result<ExperimentVO> getExperiment(@PathVariable Long id) {
        return Result.ok(experimentService.getExperiment(id));
    }

    /**
     * 矩阵对比（行=实验，列=6 指标，含 bestFlags）。
     */
    @Operation(summary = "矩阵对比")
    @GetMapping("/matrix")
    public Result<ExperimentMatrixVO> getMatrix(
            @Parameter(description = "消融分组") @RequestParam(required = false) String ablationGroup,
            @Parameter(description = "状态筛选") @RequestParam(required = false) String status) {
        return Result.ok(experimentService.getMatrix(ablationGroup, status));
    }
}

/**
 * 版本血缘控制器。
 */
@Tag(name = "VersionLineage", description = "版本血缘")
@RestController
@RequestMapping("/api/v1/versions")
@RequiredArgsConstructor
class VersionLineageController {

    private final LineageService lineageService;

    /**
     * 血缘全图（version_lineage DAG：nodes + edges）。
     */
    @Operation(summary = "血缘全图")
    @GetMapping("/trace")
    public Result<VersionTraceVO> getTrace(
            @Parameter(description = "节点类型：DATASET/MODEL/PROMPT/EXPERIMENT", required = true) @RequestParam String type,
            @Parameter(description = "节点 ID", required = true) @RequestParam Long id,
            @Parameter(description = "遍历深度（简化实现忽略）") @RequestParam(required = false) Integer depth) {
        return Result.ok(lineageService.getTrace(type, id, depth));
    }
}