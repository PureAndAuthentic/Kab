package com.kab.module.template.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.api.PageResult;
import com.kab.module.template.dto.TemplateDTO;
import com.kab.module.template.dto.TemplateImportDTO;
import com.kab.module.template.service.TemplateService;
import com.kab.module.template.vo.TemplateExportVO;
import com.kab.module.template.vo.TemplateVO;
import com.kab.module.template.vo.TemplateVersionSimpleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 模板管理控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates 接口
 */
@Tag(name = "Templates", description = "模板管理（逻辑实体，版本控制）")
@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    /**
     * 模板列表（游标分页，含当前版本概要）。
     */
    @Operation(summary = "获取模板列表")
    @GetMapping
    public PageResult<TemplateVO> list(
            @Parameter(description = "搜索关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态筛选") @RequestParam(required = false) String status,
            @Parameter(description = "游标 ID") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") Integer limit) {
        ProjectContextHolder.require();
        IPage<TemplateVO> page = templateService.list(keyword, status, cursor, limit);
        List<TemplateVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 创建模板（自动生成初始草稿版本 v1）。
     */
    @Operation(summary = "创建模板")
    @PostMapping
    public TemplateVO create(@Validated @RequestBody TemplateDTO dto) {
        ProjectContextHolder.require();
        return templateService.create(dto);
    }

    /**
     * 模板详情 + 当前版本概要。
     */
    @Operation(summary = "获取模板详情")
    @GetMapping("/{id}")
    public TemplateVO getDetail(@Parameter(description = "模板 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateService.getDetail(id);
    }

    /**
     * 更新模板名称/描述。
     */
    @Operation(summary = "更新模板")
    @PutMapping("/{id}")
    public TemplateVO update(
            @Parameter(description = "模板 ID") @PathVariable Long id,
            @Validated @RequestBody TemplateDTO dto) {
        ProjectContextHolder.require();
        return templateService.update(id, dto);
    }

    /**
     * 归档/恢复模板。
     */
    @Operation(summary = "归档/恢复模板")
    @PatchMapping("/{id}/archive")
    public void archive(
            @Parameter(description = "模板 ID") @PathVariable Long id,
            @Parameter(description = "true=归档，false=恢复") @RequestParam boolean archive) {
        ProjectContextHolder.require();
        templateService.archive(id, archive);
    }

    /**
     * 版本历史列表（游标分页）。
     */
    @Operation(summary = "获取版本历史")
    @GetMapping("/{id}/versions")
    public PageResult<TemplateVersionSimpleVO> listVersions(
            @Parameter(description = "模板 ID") @PathVariable Long id,
            @Parameter(description = "游标 ID") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") Integer limit) {
        ProjectContextHolder.require();
        IPage<TemplateVersionSimpleVO> page = templateService.listVersions(id, cursor, limit);
        List<TemplateVersionSimpleVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 导入模板 JSON（生成新模板 + DRAFT 版本）。
     */
    @Operation(summary = "导入模板")
    @PostMapping("/import")
    public TemplateVO importTemplate(@Validated @RequestBody TemplateImportDTO dto) {
        ProjectContextHolder.require();
        return templateService.importTemplate(dto);
    }

    /**
     * 导出模板 JSON（当前版本 + 字段 + 标签快照）。
     */
    @Operation(summary = "导出模板")
    @GetMapping("/{id}/export")
    public TemplateExportVO exportTemplate(@Parameter(description = "模板 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateService.exportTemplate(id);
    }
}