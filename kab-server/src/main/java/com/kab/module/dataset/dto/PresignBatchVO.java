package com.kab.module.dataset.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 媒体批量预签名响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/{id}/presign-batch POST 响应
 */
@Data
@Schema(description = "媒体批量预签名响应")
public class PresignBatchVO {

    @Schema(description = "预签名项结果列表")
    private List<PresignItemVO> items;

    @Data
    @Schema(description = "预签名项结果")
    public static class PresignItemVO {

        @Schema(description = "预签名 URL", example = "https://...")
        private String url;

        @Schema(description = "过期时间（UTC，≤15min）", example = "2026-01-15T14:45:00Z")
        private LocalDateTime expiresAt;

        @Schema(description = "分片大小（可选，视频分片场景）", example = "1048576")
        private Long partSize;
    }
}