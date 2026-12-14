package com.kab.module.version.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 数据集版本实体。
 *
 * <p>对应表：{@code dataset_version}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("dataset_version")
public class DatasetVersionEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("version_no")
    private String versionNo;

    @TableField("version_type")
    private String versionType;

    @TableField("name")
    private String name;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("calibration_id")
    private Long calibrationId;

    @TableField("split_id")
    private Long splitId;

    @TableField("episode_count")
    private Integer episodeCount;

    @TableField("frame_count")
    private Integer frameCount;

    @TableField("scene_count")
    private Integer sceneCount;

    @TableField("visibility")
    private String visibility;

    @TableField("status")
    private String status;

    @TableField("reflow_trace_id")
    private Long reflowTraceId;
}