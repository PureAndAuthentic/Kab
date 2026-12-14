package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模板版本简要 VO（用于模板列表中的 currentVersion 概要）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates GET 响应
 */
@Data
@Schema(description = "模板版本简要信息")
public class TemplateVersionSimpleVO {

    @Schema(description = "版本 ID", example = "3")
    private Long id;

    @Schema(description = "版本号", example = "v2")
    private String versionNo;

    @Schema(description = "状态 DRAFT/PUBLISHED/ARCHIVED", example = "PUBLISHED")
    private String status;

    @Schema(description = "发布时间", example = "2026-01-15T14:30:00Z")
    private java.time.LocalDateTime publishedAt;
}