package com.kab.module.export.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 导出任务实体。
 *
 * <p>对应表：{@code export_task}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("export_task")
public class ExportTaskEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("task_name")
    private String taskName;

    @TableField("export_format")
    private String exportFormat;

    @TableField("query_params")
    private String queryParams;

    @TableField("status")
    private String status;
}