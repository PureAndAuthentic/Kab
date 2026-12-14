package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 模板字段定义 DTO（用于整批 upsert）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions/fields PUT
 */
@Data
@Schema(description = "模板字段定义")
public class TemplateFieldDTO {

    @Schema(description = "字段 ID（新增时不传，更新/删除时传）", example = "3")
    private Long id;

    @NotBlank(message = "字段键名不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "字段键名格式错误：小写字母开头，仅含小写字母/数字/下划线")
    @Size(max = 64, message = "字段键名长度不能超过 64")
    @Schema(description = "字段键名", example = "action_type", requiredMode = Schema.RequiredMode.REQUIRED)
    private String fieldKey;

    @NotBlank(message = "字段显示名不能为空")
    @Size(max = 128, message = "字段显示名长度不能超过 128")
    @Schema(description = "字段显示名", example = "动作类型", requiredMode = Schema.RequiredMode.REQUIRED)
    private String fieldLabel;

    @NotNull(message = "字段类型不能为空")
    @Schema(description = "字段类型", example = "ENUM", requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"ENUM", "BOOLEAN", "NUMBER", "TEXT", "MULTI"})
    private String fieldType; // ENUM/BOOLEAN/NUMBER/TEXT/MULTI

    @Schema(description = "是否必填", example = "true")
    private Boolean isRequired = false;

    @Schema(description = "校验规则 JSON", example = "{\"min\": 0, \"max\": 100}")
    private String validationRule;

    @Schema(description = "枚举/多选选项", example = "[{\"value\": \"grasp\", \"label\": \"抓取\"}, {\"value\": \"push\", \"label\": \"推\"}]")
    private List<FieldOptionDTO> options;

    @Schema(description = "排序号", example = "1")
    private Integer sortOrder = 0;
}