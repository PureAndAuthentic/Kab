package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 导出模板/版本 JSON VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates/{id}/export、template-versions/{id}/export
 */
@Data
@Schema(description = "导出模板/版本 JSON")
public class TemplateExportVO {

    @Schema(description = "模板名", example = "抓取动作标注模板")
    private String name;

    @Schema(description = "模板描述", example = "用于机器人抓取动作的标注模板")
    private String description;

    @Schema(description = "版本号", example = "v2")
    private String versionNo;

    @Schema(description = "版本状态", example = "PUBLISHED")
    private String versionStatus;

    @Schema(description = "字段定义列表")
    private List<TemplateFieldVO> fields;

    @Schema(description = "标签列表（含层级）")
    private List<CategoryVO> categories;

    @Schema(description = "导出时间", example = "2026-01-15T14:30:00Z")
    private java.time.LocalDateTime exportedAt;
}