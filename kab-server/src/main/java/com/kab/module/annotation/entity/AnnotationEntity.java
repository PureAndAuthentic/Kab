package com.kab.module.annotation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 标注结果实体。
 *
 * <p>对应表：{@code annotation}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("annotation")
public class AnnotationEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("task_id")
    private Long taskId;

    @TableField("episode_id")
    private Long episodeId;

    @TableField("project_id")
    private Long projectId;

    @TableField("template_version_id")
    private Long templateVersionId;

    @TableField("frame_index")
    private Integer frameIndex;

    @TableField("annotation_json")
    private String annotationJson;

    @TableField("object_count")
    private Integer objectCount;

    @TableField("track_count")
    private Integer trackCount;

    @TableField("status")
    private String status;
}