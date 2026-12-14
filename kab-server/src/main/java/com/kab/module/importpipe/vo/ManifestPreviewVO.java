package com.kab.module.importpipe.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Manifest 预览响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /import-tasks/{id}/manifest/preview
 */
@Data
@Schema(description = "Manifest 预览响应")
public class ManifestPreviewVO {

    @Schema(description = "Manifest 版本", example = "1.0")
    private String version;

    @Schema(description = "Episode 概要列表")
    private List<EpisodeSummaryVO> episodes;

    @Schema(description = "Channel 概要列表")
    private List<ChannelSummaryVO> channels;

    @Schema(description = "校验结论：errors（阻塞性错误）")
    private List<ValidationIssueVO> errors;

    @Schema(description = "校验结论：warnings（非阻塞警告）")
    private List<ValidationIssueVO> warnings;

    @Data
    @Schema(description = "Episode 概要")
    public static class EpisodeSummaryVO {

        @Schema(description = "Episode 外部 ID", example = "ep_001")
        private String externalId;

        @Schema(description = "场景 ID", example = "scene_01")
        private String sceneId;

        @Schema(description = "帧数", example = "500")
        private Integer frameCount;

        @Schema(description = "时长（秒）", example = "10.5")
        private Double durationSec;
    }

    @Data
    @Schema(description = "Channel 概要")
    public static class ChannelSummaryVO {

        @Schema(description = "Channel 名称", example = "camera_front")
        private String name;

        @Schema(description = "编解码器", example = "h264")
        private String codec;

        @Schema(description = "分辨率宽", example = "1920")
        private Integer width;

        @Schema(description = "分辨率高", example = "1080")
        private Integer height;

        @Schema(description = "帧率", example = "30")
        private Integer fps;

        @Schema(description = "存储概要")
        private Map<String, Object> storageSummary;
    }

    @Data
    @Schema(description = "校验问题")
    public static class ValidationIssueVO {

        @Schema(description = "问题代码", example = "MISSING_CALIBRATION")
        private String code;

        @Schema(description = "问题描述", example = "Episode ep_001 缺少标定信息")
        private String message;

        @Schema(description = "关联 Episode ID", example = "1")
        private Long episodeId;

        @Schema(description = "关联 Channel 名称", example = "camera_front")
        private String channelName;

        @Schema(description = "建议的修复动作类型", example = "USE_DATASET_CALIBRATION",
                allowableValues = {"USE_DATASET_CALIBRATION", "IGNORE_MISSING_CALIBRATION", "SKIP_EPISODE", "OVERRIDE_FRAME_RATE"})
        private String suggestedFix;
    }
}