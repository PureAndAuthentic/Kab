package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 模板创建/更新请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates POST/PUT
 */
@Data
@Schema(description = "模板创建/更新请求")
public class TemplateDTO {

    @NotBlank(message = "模板名不能为空")
    @Size(max = 128, message = "模板名长度不能超过 128")
    @Schema(description = "模板名", example = "抓取动作标注模板", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Size(max = 512, message = "描述长度不能超过 512")
    @Schema(description = "描述", example = "用于机器人抓取动作的标注模板")
    private String description;
}