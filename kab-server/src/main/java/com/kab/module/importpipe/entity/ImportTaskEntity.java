package com.kab.module.importpipe.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 导入任务实体。
 *
 * <p>对应表：{@code import_task}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("import_task")
public class ImportTaskEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("project_id")
    private Long projectId;

    @TableField("asset_id")
    private Long assetId;

    @TableField("status")
    private String status;

    @TableField("progress")
    private Integer progress;

    @TableField("total_episodes")
    private Integer totalEpisodes;

    @TableField("processed_episodes")
    private Integer processedEpisodes;

    @TableField("error_log")
    private String errorLog;

    @TableField("started_at")
    private java.time.LocalDateTime startedAt;

    @TableField("finished_at")
    private java.time.LocalDateTime finishedAt;
}