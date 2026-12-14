package com.kab.module.template.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 动态表单渲染契约 VO（供工作台/审核台渲染，M5→M1 跨模块契约）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions/{id}/schema GET
 * <p>决策 11：Redis 分钟级缓存
 */
@Data
@Schema(description = "动态表单渲染契约")
public class TemplateSchemaVO {

    @Schema(description = "版本 ID", example = "3")
    private Long versionId;

    @Schema(description = "版本号", example = "v2")
    private String versionNo;

    @Schema(description = "字段定义列表")
    private List<TemplateFieldVO> fields;

    @Schema(description = "标签映射：categoryId -> {name, color}")
    private Map<Long, CategorySimpleVO> categoryMap;

    @Schema(description = "模板名称", example = "抓取动作标注模板")
    private String templateName;
}