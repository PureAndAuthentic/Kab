package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Episode 实体（数据片段）。
 *
 * <p>对应表：{@code episode}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("episode")
public class EpisodeEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("project_id")
    private Long projectId;

    @TableField("scene_id")
    private String sceneId;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("calibration_id")
    private Long calibrationId;

    @TableField("external_id")
    private String externalId;

    @TableField("frame_count")
    private Integer frameCount;

    @TableField("channel_count")
    private Integer channelCount;

    @TableField("duration_sec")
    private java.math.BigDecimal durationSec;

    @TableField("status")
    private String status;
}