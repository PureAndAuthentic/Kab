package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 字段选项 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 fields.options 结构
 */
@Data
@Schema(description = "字段选项")
public class FieldOptionVO {

    @Schema(description = "选项值", example = "grasp")
    private String value;

    @Schema(description = "选项标签", example = "抓取")
    private String label;
}