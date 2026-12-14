package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 新建模板版本请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions POST
 */
@Data
@Schema(description = "新建模板版本请求")
public class TemplateVersionDTO {

    @Schema(description = "复制来源版本 ID，默认当前版本", example = "1")
    private Long sourceVersionId;
}