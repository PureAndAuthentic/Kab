package com.kab.module.dataset.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 切分-Episode 关联实体。
 *
 * <p>对应表：{@code split_episode}
 */
@Data
@TableName("split_episode")
public class SplitEpisodeEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("split_id")
    private Long splitId;

    @TableField("episode_id")
    private Long episodeId;

    @TableField(value = "created_at", fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private java.time.LocalDateTime createdAt;
}