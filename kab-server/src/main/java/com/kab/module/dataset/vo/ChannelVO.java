package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 通道详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 channels GET 响应
 */
@Data
@Schema(description = "通道详情")
public class ChannelVO {

    @Schema(description = "通道 ID", example = "1")
    private Long id;

    @Schema(description = "Episode ID", example = "1")
    private Long episodeId;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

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

    @Schema(description = "对象存储路径", example = "datasets/1/episodes/1/channels/1/front.mp4")
    private String storagePath;

    @Schema(description = "坐标系定义", example = "camera_front")
    private String coordinateFrame;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;
}