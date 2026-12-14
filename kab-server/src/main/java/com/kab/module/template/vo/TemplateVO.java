package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模板列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates GET 响应
 */
@Data
@Schema(description = "模板信息")
public class TemplateVO {

    @Schema(description = "模板 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "模板名", example = "抓取动作标注模板")
    private String name;

    @Schema(description = "描述", example = "用于机器人抓取动作的标注模板")
    private String description;

    @Schema(description = "当前版本 ID", example = "3")
    private Long currentVersionId;

    @Schema(description = "状态 ACTIVE/ARCHIVED", example = "ACTIVE")
    private String status;

    @Schema(description = "当前版本概要（列表接口返回）")
    private TemplateVersionSimpleVO currentVersion;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private java.time.LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private java.time.LocalDateTime updatedAt;
}