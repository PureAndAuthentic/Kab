package com.kab.module.template.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模板实体（逻辑实体，含当前版本引用）。
 *
 * <p>对应表：{@code template}
 * <p>设计依据：docs/design/03.数据库设计.md §2.2、docs/design/04.API接口设计.md §3.3
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("template")
public class TemplateEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("name")
    private String name;

    @TableField("description")
    private String description;

    @TableField("current_version_id")
    private Long currentVersionId;

    @TableField("status")
    private String status; // ACTIVE / ARCHIVED
}