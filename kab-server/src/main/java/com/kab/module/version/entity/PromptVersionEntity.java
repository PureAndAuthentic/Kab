package com.kab.module.version.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 提示词版本实体。
 *
 * <p>对应表：{@code prompt_version}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("prompt_version")
public class PromptVersionEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("version_no")
    private String versionNo;

    @TableField("name")
    private String name;

    @TableField("content")
    private String content;

    @TableField("visibility")
    private String visibility;

    @TableField("status")
    private String status;
}