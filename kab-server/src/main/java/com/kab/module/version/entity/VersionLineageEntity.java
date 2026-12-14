package com.kab.module.version.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.ImmutableBaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 版本血缘关系实体。
 *
 * <p>对应表：{@code version_lineage}
 * <p>血缘关系为不可变记录，仅包含创建审计字段。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("version_lineage")
public class VersionLineageEntity extends ImmutableBaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_id")
    private Long sourceId;

    @TableField("target_type")
    private String targetType;

    @TableField("target_id")
    private Long targetId;

    @TableField("relation_type")
    private String relationType;
}
