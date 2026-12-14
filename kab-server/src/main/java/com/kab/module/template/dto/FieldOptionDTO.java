package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 字段选项 DTO（ENUM/MULTI 类型使用）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 fields 元素结构
 */
@Data
@Schema(description = "字段选项")
public class FieldOptionDTO {

    @NotBlank(message = "选项值不能为空")
    @Schema(description = "选项值", example = "grasp", requiredMode = Schema.RequiredMode.REQUIRED)
    private String value;

    @NotBlank(message = "选项标签不能为空")
    @Schema(description = "选项标签", example = "抓取", requiredMode = Schema.RequiredMode.REQUIRED)
    private String label;
}