package com.kab.module.template.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 标签创建/更新请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 categories POST/PUT
 */
@Data
@Schema(description = "标签创建/更新请求")
public class CategoryDTO {

    @NotBlank(message = "标签名不能为空")
    @Size(max = 64, message = "标签名长度不能超过 64")
    @Schema(description = "标签名", example = "抓取动作", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "父标签 ID，根节点为 null", example = "1")
    private Long parentId;

    @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "颜色格式必须为 #RRGGBB")
    @Schema(description = "颜色 #hex", example = "#FF5722")
    private String color;

    @Schema(description = "排序号", example = "0")
    private Integer sortOrder = 0;
}