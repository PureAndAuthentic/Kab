package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Episode 列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes GET 响应
 */
@Data
@Schema(description = "Episode 信息")
public class EpisodeVO {

    @Schema(description = "Episode ID", example = "1")
    private Long id;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "场景 ID", example = "scene_001")
    private String sceneId;

    @Schema(description = "绑定的模板版本 ID", example = "5")
    private Long templateVersionId;

    @Schema(description = "当前标定版本 ID", example = "2")
    private Long calibrationId;

    @Schema(description = "外部标识", example = "episode_001")
    private String externalId;

    @Schema(description = "帧数", example = "500")
    private Integer frameCount;

    @Schema(description = "通道数", example = "6")
    private Integer channelCount;

    @Schema(description = "时长（秒）", example = "10.5")
    private BigDecimal durationSec;

    @Schema(description = "状态 PENDING/READY/FAILED", example = "READY")
    private String status;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;

    // 详情接口额外返回
    @Schema(description = "通道概要列表")
    private List<ChannelSimpleVO> channels;

    @Schema(description = "标定版本号", example = "v1")
    private String calibrationVersionNo;

    @Data
    @Schema(description = "通道概要")
    public static class ChannelSimpleVO {

        @Schema(description = "通道 ID", example = "1")
        private Long id;

        @Schema(description = "通道类型 CAMERA/LIDAR/IMU/RADAR", example = "CAMERA")
        private String channelType;

        @Schema(description = "通道名", example = "front.mp4")
        private String channelName;

        @Schema(description = "编码格式", example = "h264")
        private String codec;

        @Schema(description = "宽（像素）", example = "1920")
        private Integer width;

        @Schema(description = "高（像素）", example = "1080")
        private Integer height;

        @Schema(description = "帧率", example = "30.0")
        private BigDecimal fps;

        @Schema(description = "帧数", example = "500")
        private Integer frameCount;
    }
}