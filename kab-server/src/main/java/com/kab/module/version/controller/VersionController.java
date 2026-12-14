package com.kab.module.version.controller;

import com.kab.common.api.PageResult;
import com.kab.common.api.Result;
import com.kab.module.version.dto.DatasetVersionCreateDTO;
import com.kab.module.version.dto.ModelVersionCreateDTO;
import com.kab.module.version.dto.PromptVersionCreateDTO;
import com.kab.module.version.service.VersionService;
import com.kab.module.version.vo.DatasetVersionVO;
import com.kab.module.version.vo.ModelVersionVO;
import com.kab.module.version.vo.PromptVersionVO;
import com.kab.module.version.vo.VersionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 版本控制控制器（统一版本视图 + 三类版本单独管理）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10
 */
@Tag(name = "Versions", description = "版本控制")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class VersionController {

    private final VersionService versionService;

    /* ==================== 统一版本视图 ==================== */

    /**
     * 统一版本列表（GET /versions）。
     */
    @Operation(summary = "统一版本列表（五类版本合并）")
    @GetMapping("/versions")
    public Result<List<VersionVO>> listVersions(
            @Parameter(description = "版本类型：A/B/C/D/E") @RequestParam(required = false) String type,
            @Parameter(description = "状态筛选") @RequestParam(required = false) String status,
            @Parameter(description = "可见性筛选") @RequestParam(required = false) String visibility) {
        return Result.ok(versionService.listVersions(type, status, visibility));
    }

    /* ==================== 数据集版本 (A/B) ==================== */

    /**
     * 发布数据集版本。
     */
    @Operation(summary = "发布数据集版本")
    @PostMapping("/dataset-versions")
    public Result<DatasetVersionVO> createDatasetVersion(@Valid @RequestBody DatasetVersionCreateDTO dto) {
        return Result.ok(versionService.createDatasetVersion(dto));
    }

    /**
     * 数据集版本列表。
     */
    @Operation(summary = "数据集版本列表")
    @GetMapping("/dataset-versions")
    public Result<PageResult<DatasetVersionVO>> listDatasetVersions(
            @Parameter(description = "版本类型 A/B") @RequestParam(required = false) String versionType,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "可见性") @RequestParam(required = false) String visibility,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        // 简化：复用统一列表逻辑
        List<DatasetVersionVO> all = versionService.listVersions(versionType, status, visibility)
                .stream()
                .filter(v -> "A".equals(v.getType()) || "B".equals(v.getType()))
                .map(v -> versionService.getDatasetVersion(v.getId()))
                .collect(java.util.stream.Collectors.toList());

        int pageSize = limit != null ? limit : 20;
        int start = cursor != null ? (int) (cursor / pageSize) * pageSize : 0;
        List<DatasetVersionVO> page = all.stream().skip(start).limit(pageSize).collect(java.util.stream.Collectors.toList());
        String nextCursor = (start + page.size() < all.size()) ? String.valueOf(start + page.size()) : null;

        return Result.ok(PageResult.of(page, nextCursor));
    }

    /**
     * 数据集版本详情。
     */
    @Operation(summary = "数据集版本详情")
    @GetMapping("/dataset-versions/{id}")
    public Result<DatasetVersionVO> getDatasetVersion(@PathVariable Long id) {
        return Result.ok(versionService.getDatasetVersion(id));
    }

    /**
     * 归档数据集版本。
     */
    @Operation(summary = "归档数据集版本")
    @PatchMapping("/dataset-versions/{id}")
    public Result<Void> archiveDatasetVersion(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility) {
        if ("ARCHIVED".equals(status)) {
            versionService.archiveDatasetVersion(id);
        }
        // visibility 变更暂不实现
        return Result.ok(null);
    }

    /* ==================== 模型版本 (C/D) ==================== */

    /**
     * 登记模型版本。
     */
    @Operation(summary = "登记模型版本")
    @PostMapping("/model-versions")
    public Result<ModelVersionVO> createModelVersion(@Valid @RequestBody ModelVersionCreateDTO dto) {
        return Result.ok(versionService.createModelVersion(dto));
    }

    /**
     * 模型版本列表。
     */
    @Operation(summary = "模型版本列表")
    @GetMapping("/model-versions")
    public Result<PageResult<ModelVersionVO>> listModelVersions(
            @Parameter(description = "版本类型 C/D") @RequestParam(required = false) String versionType,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "可见性") @RequestParam(required = false) String visibility,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        List<ModelVersionVO> all = versionService.listVersions(versionType, status, visibility)
                .stream()
                .filter(v -> "C".equals(v.getType()) || "D".equals(v.getType()))
                .map(v -> versionService.getModelVersion(v.getId()))
                .collect(java.util.stream.Collectors.toList());

        int pageSize = limit != null ? limit : 20;
        int start = cursor != null ? (int) (cursor / pageSize) * pageSize : 0;
        List<ModelVersionVO> page = all.stream().skip(start).limit(pageSize).collect(java.util.stream.Collectors.toList());
        String nextCursor = (start + page.size() < all.size()) ? String.valueOf(start + page.size()) : null;

        return Result.ok(PageResult.of(page, nextCursor));
    }

    /**
     * 模型版本详情。
     */
    @Operation(summary = "模型版本详情")
    @GetMapping("/model-versions/{id}")
    public Result<ModelVersionVO> getModelVersion(@PathVariable Long id) {
        return Result.ok(versionService.getModelVersion(id));
    }

    /**
     * 归档模型版本。
     */
    @Operation(summary = "归档模型版本")
    @PatchMapping("/model-versions/{id}")
    public Result<Void> archiveModelVersion(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility) {
        if ("ARCHIVED".equals(status)) {
            versionService.archiveModelVersion(id);
        }
        return Result.ok(null);
    }

    /* ==================== 提示词版本 (E) ==================== */

    /**
     * 创建提示词版本。
     */
    @Operation(summary = "创建提示词版本")
    @PostMapping("/prompt-versions")
    public Result<PromptVersionVO> createPromptVersion(@Valid @RequestBody PromptVersionCreateDTO dto) {
        return Result.ok(versionService.createPromptVersion(dto));
    }

    /**
     * 提示词版本列表。
     */
    @Operation(summary = "提示词版本列表")
    @GetMapping("/prompt-versions")
    public Result<PageResult<PromptVersionVO>> listPromptVersions(
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "可见性") @RequestParam(required = false) String visibility,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        List<PromptVersionVO> all = versionService.listVersions("E", status, visibility)
                .stream()
                .map(v -> versionService.getPromptVersion(v.getId()))
                .collect(java.util.stream.Collectors.toList());

        int pageSize = limit != null ? limit : 20;
        int start = cursor != null ? (int) (cursor / pageSize) * pageSize : 0;
        List<PromptVersionVO> page = all.stream().skip(start).limit(pageSize).collect(java.util.stream.Collectors.toList());
        String nextCursor = (start + page.size() < all.size()) ? String.valueOf(start + page.size()) : null;

        return Result.ok(PageResult.of(page, nextCursor));
    }

    /**
     * 提示词版本详情。
     */
    @Operation(summary = "提示词版本详情")
    @GetMapping("/prompt-versions/{id}")
    public Result<PromptVersionVO> getPromptVersion(@PathVariable Long id) {
        return Result.ok(versionService.getPromptVersion(id));
    }

    /**
     * 归档提示词版本。
     */
    @Operation(summary = "归档提示词版本")
    @PatchMapping("/prompt-versions/{id}")
    public Result<Void> archivePromptVersion(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility) {
        if ("ARCHIVED".equals(status)) {
            versionService.archivePromptVersion(id);
        }
        return Result.ok(null);
    }
}