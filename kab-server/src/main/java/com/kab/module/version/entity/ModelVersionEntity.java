package com.kab.module.version.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模型版本实体。
 *
 * <p>对应表：{@code model_version}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("model_version")
public class ModelVersionEntity extends BaseEntity {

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

    @TableField("framework")
    private String framework;

    @TableField("weights_path")
    private String weightsPath;

    @TableField("sha256")
    private String sha256;

    @TableField("hyperparams")
    private String hyperparams;

    @TableField("source_dataset_version_id")
    private Long sourceDatasetVersionId;

    @TableField("training_job_ref")
    private String trainingJobRef;

    @TableField("visibility")
    private String visibility;

    @TableField("status")
    private String status;
}