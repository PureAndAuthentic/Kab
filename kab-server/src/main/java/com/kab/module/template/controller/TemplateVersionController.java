package com.kab.module.template.controller;

import com.kab.common.context.ProjectContextHolder;
import com.kab.module.template.dto.TemplateFieldDTO;
import com.kab.module.template.dto.TemplateVersionDTO;
import com.kab.module.template.service.TemplateVersionService;
import com.kab.module.template.vo.TemplateExportVO;
import com.kab.module.template.vo.TemplateFieldVO;
import com.kab.module.template.vo.TemplateSchemaVO;
import com.kab.module.template.vo.TemplateVersionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 模板版本管理控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions 接口
 * <p>决策 9：版本发布后不可变
 * <p>决策 11：schema 契约 Redis 分钟级缓存
 */
@Tag(name = "TemplateVersions", description = "模板版本管理（发布后不可变，动态表单契约）")
@RestController
@RequestMapping("/api/v1/template-versions")
@RequiredArgsConstructor
public class TemplateVersionController {

    private final TemplateVersionService templateVersionService;

    /**
     * 新建草稿版本（复制来源版本，默认当前版本）。
     */
    @Operation(summary = "创建新版本（草稿）")
    @PostMapping
    public TemplateVersionVO createVersion(
            @Parameter(description = "模板 ID") @RequestParam Long templateId,
            @Validated @RequestBody TemplateVersionDTO dto) {
        ProjectContextHolder.require();
        return templateVersionService.createVersion(templateId, dto);
    }

    /**
     * 版本详情 + fields[] + categoryIds。
     */
    @Operation(summary = "获取版本详情")
    @GetMapping("/{id}")
    public TemplateVersionVO getVersionDetail(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateVersionService.getVersionDetail(id);
    }

    /**
     * 整批 upsert 字段定义（仅 DRAFT 版本）。
     */
    @Operation(summary = "批量更新字段定义（仅 DRAFT）")
    @PutMapping("/{id}/fields")
    public List<TemplateFieldVO> upsertFields(
            @Parameter(description = "版本 ID") @PathVariable Long id,
            @Validated @RequestBody List<TemplateFieldDTO> fieldDTOs) {
        ProjectContextHolder.require();
        return templateVersionService.upsertFields(id, fieldDTOs);
    }

    /**
     * 发布版本（结构校验 → PUBLISHED，置 template.current_version_id）。
     */
    @Operation(summary = "发布版本")
    @PostMapping("/{id}/publish")
    public TemplateVersionVO publish(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateVersionService.publish(id);
    }

    /**
     * 克隆为新的 DRAFT 版本（版本迭代入口）。
     */
    @Operation(summary = "克隆为新草稿版本")
    @PostMapping("/{id}/clone")
    public TemplateVersionVO clone(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateVersionService.clone(id);
    }

    /**
     * 归档版本（当前版本不可归档）。
     */
    @Operation(summary = "归档版本")
    @PatchMapping("/{id}/archive")
    public void archive(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        templateVersionService.archive(id);
    }

    /**
     * 导出版本 JSON（field_schema 快照）。
     */
    @Operation(summary = "导出版本 JSON")
    @GetMapping("/{id}/export")
    public TemplateExportVO exportVersion(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateVersionService.exportVersion(id);
    }

    /**
     * 动态表单渲染契约（fields + 选项 + 标签映射 + 校验规则，供工作台/审核台渲染）。
     * Redis 分钟级缓存。
     */
    @Operation(summary = "获取动态表单 Schema 契约")
    @GetMapping("/{id}/schema")
    public TemplateSchemaVO getSchema(@Parameter(description = "版本 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return templateVersionService.getSchema(id);
    }
}