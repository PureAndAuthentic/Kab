package com.kab.module.review.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 审核记录实体。
 *
 * <p>对应表：{@code review_record}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("review_record")
public class ReviewRecordEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("task_id")
    private Long taskId;

    @TableField("project_id")
    private Long projectId;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("action")
    private String action;

    @TableField("reject_reason")
    private String rejectReason;

    @TableField("reviewed_at")
    private java.time.LocalDateTime reviewedAt;
}