package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 时间戳定位帧索引响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/{id}/frames/locate GET 响应
 */
@Data
@Schema(description = "时间戳定位帧索引结果")
public class FrameLocateVO {

    @Schema(description = "通道 ID -> 帧索引映射，无命中返回 null", example = "{\"1\": 100, \"2\": 99}")
    private Map<Long, Integer> channelFrameMap;
}