package com.kab.module.version.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 消融实验实体。
 *
 * <p>对应表：{@code experiment}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("experiment")
public class ExperimentEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("ablation_group")
    private String ablationGroup;

    @TableField("seq")
    private Integer seq;

    @TableField("name")
    private String name;

    @TableField("dataset_version_id")
    private Long datasetVersionId;

    @TableField("model_version_id")
    private Long modelVersionId;

    @TableField("prompt_version_id")
    private Long promptVersionId;

    @TableField("status")
    private String status;

    @TableField("metrics_json")
    private String metricsJson;

    @TableField("config_snapshot")
    private String configSnapshot;

    @TableField("sample_size")
    private Integer sampleSize;
}