package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 标定实体（版本化）。
 *
 * <p>对应表：{@code calibration}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("calibration")
public class CalibrationEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("project_id")
    private Long projectId;

    @TableField("version_no")
    private String versionNo;

    @TableField("source_episode_id")
    private Long sourceEpisodeId;

    @TableField("extrinsic_matrix")
    private String extrinsicMatrix;

    @TableField("time_offset_sec")
    private BigDecimal timeOffsetSec;

    @TableField("target_frame")
    private String targetFrame;

    @TableField("status")
    private String status;
}