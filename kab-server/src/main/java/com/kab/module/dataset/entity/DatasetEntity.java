package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 数据集实体。
 *
 * <p>对应表：{@code dataset}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("dataset")
public class DatasetEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("name")
    private String name;

    @TableField("description")
    private String description;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("status")
    private String status;

    @TableField("episode_count")
    private Integer episodeCount;

    @TableField("frame_count")
    private Integer frameCount;

    @TableField("split_config")
    private String splitConfig;
}