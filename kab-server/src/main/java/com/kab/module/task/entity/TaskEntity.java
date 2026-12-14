package com.kab.module.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 任务实体。
 *
 * <p>对应表：{@code task}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("task")
public class TaskEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("episode_id")
    private Long episodeId;

    @TableField("project_id")
    private Long projectId;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("assignee_id")
    private Long assigneeId;

    @TableField("status")
    private String status;

    @TableField("priority")
    private String priority;

    @TableField("waiting_since")
    private java.time.LocalDateTime waitingSince;

    @TableField("lease_owner")
    private Long leaseOwner;

    @TableField("lease_expire_at")
    private java.time.LocalDateTime leaseExpireAt;

    @TableField("reclaim_count")
    private Integer reclaimCount;

    @TableField("is_high_difficulty")
    private Boolean isHighDifficulty;

    @TableField("submitter_id")
    private Long submitterId;

    @TableField("submit_at")
    private java.time.LocalDateTime submitAt;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("review_at")
    private java.time.LocalDateTime reviewAt;

    @TableField("qc_inspector_id")
    private Long qcInspectorId;

    @TableField("qc_at")
    private java.time.LocalDateTime qcAt;
}