package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 时间轴映射实体（百万帧级大表，无 updated_at/created_by）。
 *
 * <p>对应表：{@code frame_map}
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.3.6（决策 3 / DB-2：关系表 + 复合索引）
 */
@Data
@TableName("frame_map")
public class FrameMapEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("episode_id")
    private Long episodeId;

    @TableField("channel_id")
    private Long channelId;

    @TableField("frame_index")
    private Integer frameIndex;

    @TableField("timestamp_us")
    private Long timestampUs;

    @TableField("channel_frame_index")
    private Integer channelFrameIndex;

    @TableField(value = "created_at", fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private java.time.LocalDateTime createdAt;
}