package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 时间轴映射查询响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/{id}/frames GET 响应
 */
@Data
@Schema(description = "时间轴映射查询结果")
public class FrameMapVO {

    @Schema(description = "映射列表")
    private List<FrameMapItemVO> items;

    @Schema(description = "下一页游标（base64 编码的 frame_index）")
    private String nextCursor;

    @Schema(description = "是否有更多", example = "true")
    private Boolean hasMore;

    @Data
    @Schema(description = "单帧映射项")
    public static class FrameMapItemVO {

        @Schema(description = "全局帧索引（唯一权威）", example = "100")
        private Integer frameIndex;

        @Schema(description = "时间戳（微秒）", example = "3333333")
        private Long timestampUs;

        @Schema(description = "通道帧映射列表")
        private List<ChannelFrameVO> channels;

        @Data
        @Schema(description = "通道帧映射")
        public static class ChannelFrameVO {

            @Schema(description = "通道 ID", example = "1")
            private Long channelId;

            @Schema(description = "通道内帧序号", example = "100")
            private Integer channelFrameIndex;
        }
    }
}