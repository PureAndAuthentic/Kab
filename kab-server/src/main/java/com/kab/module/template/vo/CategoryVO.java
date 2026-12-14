package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 标签树 VO（树形结构，含引用计数可选）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 categories GET 响应
 */
@Data
@Schema(description = "标签树节点")
public class CategoryVO {

    @Schema(description = "标签 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "父标签 ID", example = "0")
    private Long parentId;

    @Schema(description = "标签名", example = "抓取动作")
    private String name;

    @Schema(description = "颜色 #hex", example = "#FF5722")
    private String color;

    @Schema(description = "排序号", example = "0")
    private Integer sortOrder;

    @Schema(description = "子标签列表")
    private List<CategoryVO> children;

    @Schema(description = "引用计数（withUsage=true 时返回）", example = "5")
    private Integer usageCount;
}