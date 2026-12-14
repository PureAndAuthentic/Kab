package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 模板字段 VO（与 template_field 表一一对应）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 fields 元素结构
 */
@Data
@Schema(description = "模板字段定义")
public class TemplateFieldVO {

    @Schema(description = "字段 ID", example = "3")
    private Long id;

    @Schema(description = "字段键名", example = "action_type")
    private String fieldKey;

    @Schema(description = "字段显示名", example = "动作类型")
    private String fieldLabel;

    @Schema(description = "字段类型 ENUM/BOOLEAN/NUMBER/TEXT/MULTI", example = "ENUM")
    private String fieldType;

    @Schema(description = "是否必填", example = "true")
    private Boolean isRequired;

    @Schema(description = "校验规则", example = "{\"min\": null, \"max\": null}")
    private String validationRule;

    @Schema(description = "枚举/多选选项")
    private List<FieldOptionVO> options;

    @Schema(description = "排序号", example = "1")
    private Integer sortOrder;
}