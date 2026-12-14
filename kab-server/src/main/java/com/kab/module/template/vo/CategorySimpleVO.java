package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 标签简要 VO（用于 schema 契约中的 categoryMap）。
 */
@Data
@Schema(description = "标签简要信息")
public class CategorySimpleVO {

    @Schema(description = "标签 ID", example = "1")
    private Long id;

    @Schema(description = "标签名", example = "抓取动作")
    private String name;

    @Schema(description = "颜色 #hex", example = "#FF5722")
    private String color;
}