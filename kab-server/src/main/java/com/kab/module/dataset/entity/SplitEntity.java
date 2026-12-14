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
 * 切分实体。
 *
 * <p>对应表：{@code split}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("split")
public class SplitEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("project_id")
    private Long projectId;

    @TableField("split_name")
    private String splitName;

    @TableField("split_type")
    private String splitType;

    @TableField("ratio")
    private BigDecimal ratio;

    @TableField("episode_count")
    private Integer episodeCount;
}