package com.kab.module.dataset.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 媒体批量预签名请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/{id}/presign-batch POST
 */
@Data
@Schema(description = "媒体批量预签名请求")
public class PresignBatchDTO {

    @Schema(description = "预签名项列表（最多 20 项）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "预签名项列表不能为空")
    @Size(max = 20, message = "预签名项最多 20 项")
    private List<PresignItemDTO> items;

    @Data
    @Schema(description = "预签名项")
    public static class PresignItemDTO {

        @Schema(description = "通道 ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "通道 ID 不能为空")
        private Long channelId;

        @Schema(description = "用途 VIDEO_RANGE/POINTCLOUD_LOD/RAW", example = "VIDEO_RANGE",
                requiredMode = Schema.RequiredMode.REQUIRED,
                allowableValues = {"VIDEO_RANGE", "POINTCLOUD_LOD", "RAW"})
        @NotNull(message = "用途不能为空")
        private String purpose;

        @Schema(description = "起始秒数（VIDEO_RANGE）", example = "0")
        private Integer fromSec;

        @Schema(description = "结束秒数（VIDEO_RANGE）", example = "10")
        private Integer toSec;

        @Schema(description = "LOD 级别（POINTCLOUD_LOD）", example = "1")
        private Integer lodLevel;

        @Schema(description = "起始帧索引（RAW）", example = "0")
        private Integer frameFrom;

        @Schema(description = "结束帧索引（RAW）", example = "100")
        private Integer frameTo;
    }
}