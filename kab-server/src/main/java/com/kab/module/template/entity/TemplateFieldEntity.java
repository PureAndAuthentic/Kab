package com.kab.module.template.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模板字段定义实体（与 template_version 关联，版本发布后不可变）。
 *
 * <p>对应表：{@code template_field}
 * <p>设计依据：docs/design/03.数据库设计.md §2.4、docs/design/04.API接口设计.md §3.3
 * <p>field_type ∈ ENUM/BOOLEAN/NUMBER/TEXT/MULTI
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("template_field")
public class TemplateFieldEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("field_key")
    private String fieldKey; // 1-64, 正则 ^[a-z][a-z0-9_]*$

    @TableField("field_label")
    private String fieldLabel;

    @TableField("field_type")
    private String fieldType; // ENUM/BOOLEAN/NUMBER/TEXT/MULTI

    @TableField("is_required")
    private Integer isRequired; // 0/1

    @TableField("validation_rule")
    private String validationRule; // JSON, 如 {"min": 0, "max": 100}

    @TableField("options")
    private String options; // JSON 数组，ENUM/MULTI 必填

    @TableField("sort_order")
    private Integer sortOrder;
}