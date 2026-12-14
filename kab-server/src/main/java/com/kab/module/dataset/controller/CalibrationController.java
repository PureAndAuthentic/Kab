package com.kab.module.dataset.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.kab.common.api.PageResult;
import com.kab.common.context.ProjectContextHolder;
import com.kab.module.dataset.dto.CalibrationDTO;
import com.kab.module.dataset.service.CalibrationService;
import com.kab.module.dataset.vo.CalibrationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 标定版本控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 calibrations 接口
 */
@Tag(name = "Calibrations", description = "标定版本管理（版本化）")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CalibrationController {

    private final CalibrationService calibrationService;

    /**
     * 标定版本列表。
     */
    @Operation(summary = "标定版本列表")
    @GetMapping("/datasets/{id}/calibrations")
    public PageResult<CalibrationVO> list(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<CalibrationVO> page = calibrationService.list(id, cursor, limit);
        List<CalibrationVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 新建标定版本（矩阵结构校验）。
     */
    @Operation(summary = "新建标定版本")
    @PostMapping("/datasets/{id}/calibrations")
    public CalibrationVO create(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Validated @RequestBody CalibrationDTO dto) {
        ProjectContextHolder.require();
        return calibrationService.create(id, dto);
    }

    /**
     * 弃用标定版本（被 PENDING 导入任务引用不可弃用）。
     */
    @Operation(summary = "弃用标定版本")
    @PatchMapping("/calibrations/{id}")
    public void deprecate(@Parameter(description = "标定 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        calibrationService.deprecate(id);
    }
}