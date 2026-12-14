package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 场景组实体（按 scene_id 分组防泄漏）。
 *
 * <p>对应表：{@code scene_group}
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.3.2（决策 19）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("scene_group")
public class SceneGroupEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("project_id")
    private Long projectId;

    @TableField("scene_id")
    private String sceneId;

    @TableField("episode_count")
    private Integer episodeCount;
}