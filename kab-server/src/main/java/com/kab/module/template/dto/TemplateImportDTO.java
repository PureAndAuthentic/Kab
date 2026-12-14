package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 导入模板请求 DTO（multipart 或 JSON body）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates/{id}/import POST
 */
@Data
@Schema(description = "导入模板请求")
public class TemplateImportDTO {

    @NotBlank(message = "模板名不能为空")
    @Size(max = 128, message = "模板名长度不能超过 128")
    @Schema(description = "新模板名", example = "抓取动作标注模板 v2", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Size(max = 512, message = "描述长度不能超过 512")
    @Schema(description = "描述", example = "从 JSON 导入的模板")
    private String description;

    @NotNull(message = "模板 JSON 不能为空")
    @Schema(description = "模板 JSON 结构（含版本、字段、标签映射）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateJson; // JSON 字符串，前端可 multipart 上传或直接 JSON body
}