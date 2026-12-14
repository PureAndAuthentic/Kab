package com.kab.module.template.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模板版本实体（发布后不可变）。
 *
 * <p>对应表：{@code template_version}
 * <p>设计依据：docs/design/03.数据库设计.md §2.3、docs/design/04.API接口设计.md §3.3
 * <p>决策 9：版本发布后不可变，字段定义存 field_schema JSON 快照
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("template_version")
public class TemplateVersionEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("template_id")
    private Long templateId;

    @TableField("version_no")
    private String versionNo; // v1, v2, ...

    @TableField("status")
    private String status; // DRAFT / PUBLISHED / ARCHIVED

    @TableField("field_schema")
    private String fieldSchema; // JSON 字符串，字段定义快照

    @TableField("category_ids")
    private String categoryIds; // JSON 字符串，引用标签 ID 集合

    @TableField("published_at")
    private java.time.LocalDateTime publishedAt;

    @TableField("published_by")
    private Long publishedBy;
}