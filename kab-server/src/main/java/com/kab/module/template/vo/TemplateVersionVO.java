package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 模板版本详情 VO（含字段定义与标签 ID 集合）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions GET 响应
 */
@Data
@Schema(description = "模板版本详情")
public class TemplateVersionVO {

    @Schema(description = "版本 ID", example = "3")
    private Long id;

    @Schema(description = "所属模板 ID", example = "1")
    private Long templateId;

    @Schema(description = "版本号", example = "v2")
    private String versionNo;

    @Schema(description = "状态 DRAFT/PUBLISHED/ARCHIVED", example = "PUBLISHED")
    private String status;

    @Schema(description = "字段定义列表")
    private List<TemplateFieldVO> fields;

    @Schema(description = "引用的标签 ID 集合")
    private List<Long> categoryIds;

    @Schema(description = "发布时间", example = "2026-01-15T14:30:00Z")
    private java.time.LocalDateTime publishedAt;

    @Schema(description = "发布人 ID", example = "1")
    private Long publishedBy;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private java.time.LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private java.time.LocalDateTime updatedAt;
}