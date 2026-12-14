package com.kab.module.importpipe.controller;

import com.kab.common.api.PageResult;
import com.kab.common.api.Result;
import com.kab.module.importpipe.dto.ImportTaskCreateDTO;
import com.kab.module.importpipe.dto.ImportTaskValidateDTO;
import com.kab.module.importpipe.dto.ManifestPreviewDTO;
import com.kab.module.importpipe.service.ImportTaskService;
import com.kab.module.importpipe.vo.ImportTaskVO;
import com.kab.module.importpipe.vo.ManifestPreviewVO;
import com.kab.module.importpipe.vo.SplitPreviewVO;
import com.kab.module.importpipe.vo.StageProgressVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 导入任务控制器（6 阶段异步管道编排 API）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 import-tasks 接口
 */
@Tag(name = "ImportTask", description = "导入任务（异步管道编排）")
@RestController
@RequestMapping("/api/v1/import-tasks")
@RequiredArgsConstructor
public class ImportTaskController {

    private final ImportTaskService importTaskService;

    /**
     * 创建导入任务（支持幂等键）。
     *
     * @param dto              创建参数
     * @param idempotencyKey   幂等键（Header: Idempotency-Key）
     * @return 导入任务详情
     */
    @Operation(summary = "创建导入任务")
    @PostMapping
    public Result<ImportTaskVO> create(
            @Valid @RequestBody ImportTaskCreateDTO dto,
            @Parameter(description = "幂等键", example = "import-20261211-001")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return Result.ok(importTaskService.create(dto, idempotencyKey));
    }

    /**
     * 导入任务列表（游标分页）。
     */
    @Operation(summary = "导入任务列表")
    @GetMapping
    public Result<PageResult<ImportTaskVO>> list(
            @Parameter(description = "状态筛选") @RequestParam(required = false) String status,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        return Result.ok(importTaskService.list(status, cursor, limit));
    }

    /**
     * 导入任务详情。
     */
    @Operation(summary = "导入任务详情")
    @GetMapping("/{id}")
    public Result<ImportTaskVO> detail(@PathVariable Long id) {
        return Result.ok(importTaskService.getDetail(id));
    }

    /**
     * Manifest 解析预览（不持久化，仅预览）。
     */
    @Operation(summary = "Manifest 解析预览")
    @PostMapping("/{id}/manifest/preview")
    public Result<ManifestPreviewVO> previewManifest(
            @PathVariable Long id,
            @Valid @RequestBody ManifestPreviewDTO dto) {
        return Result.ok(importTaskService.previewManifest(id, dto));
    }

    /**
     * 应用修复项并复验。
     */
    @Operation(summary = "应用修复项并复验")
    @PostMapping("/{id}/validate")
    public Result<ManifestPreviewVO> validate(
            @PathVariable Long id,
            @Valid @RequestBody ImportTaskValidateDTO dto) {
        return Result.ok(importTaskService.validate(id, dto));
    }

    /**
     * 切分预览。
     */
    @Operation(summary = "切分预览")
    @GetMapping("/{id}/split-preview")
    public Result<SplitPreviewVO> splitPreview(@PathVariable Long id) {
        return Result.ok(importTaskService.splitPreview(id));
    }

    /**
     * 提交异步解析（发送 MQ 启动 6 阶段管道）。
     *
     * @param id               导入任务 ID
     * @param idempotencyKey   幂等键（Header: Idempotency-Key）
     */
    @Operation(summary = "提交异步解析")
    @PostMapping("/{id}/submit")
    public Result<Void> submit(
            @PathVariable Long id,
            @Parameter(description = "幂等键", example = "import-submit-20261211-001")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        importTaskService.submit(id);
        return Result.ok();
    }

    /**
     * 取消导入任务（仅非终态）。
     */
    @Operation(summary = "取消导入任务")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        importTaskService.cancel(id);
        return Result.ok();
    }

    /**
     * 阶段级进度查询。
     */
    @Operation(summary = "阶段级进度查询")
    @GetMapping("/{id}/progress")
    public Result<List<StageProgressVO>> progress(@PathVariable Long id) {
        return Result.ok(importTaskService.getProgress(id));
    }
}