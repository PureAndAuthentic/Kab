package com.kab.module.review.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 质检记录实体。
 *
 * <p>对应表：{@code qc_record}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("qc_record")
public class QCRecordEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("task_id")
    private Long taskId;

    @TableField("project_id")
    private Long projectId;

    @TableField("qc_inspector_id")
    private Long qcInspectorId;

    @TableField("is_qualified")
    private Boolean isQualified;

    @TableField("total_score")
    private java.math.BigDecimal totalScore;

    @TableField("sampled_at")
    private java.time.LocalDateTime sampledAt;
}