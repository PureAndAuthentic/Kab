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
 * 数据通道实体。
 *
 * <p>对应表：{@code channel}
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("channel")
public class ChannelEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("episode_id")
    private Long episodeId;

    @TableField("project_id")
    private Long projectId;

    @TableField("channel_type")
    private String channelType;

    @TableField("channel_name")
    private String channelName;

    @TableField("codec")
    private String codec;

    @TableField("width")
    private Integer width;

    @TableField("height")
    private Integer height;

    @TableField("fps")
    private BigDecimal fps;

    @TableField("frame_count")
    private Integer frameCount;

    @TableField("storage_path")
    private String storagePath;

    @TableField("coordinate_frame")
    private String coordinateFrame;
}