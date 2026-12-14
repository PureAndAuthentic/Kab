package com.kab.module.importpipe.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 切分预览响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 GET /import-tasks/{id}/split-preview
 */
@Data
@Schema(description = "切分预览响应")
public class SplitPreviewVO {

    @Schema(description = "切分类型", example = "RATIO",
            allowableValues = {"RATIO", "MANUAL"})
    private String splitType;

    @Schema(description = "预计分布")
    private List<SplitDistributionVO> distributions;

    @Data
    @Schema(description = "单个切分分布")
    public static class SplitDistributionVO {

        @Schema(description = "切分 ID", example = "1")
        private Long splitId;

        @Schema(description = "切分名称", example = "TRAIN")
        private String splitName;

        @Schema(description = "切分比例/数量", example = "0.8")
        private Object ratioOrCount;

        @Schema(description = "预计 Episode 数", example = "80")
        private Integer episodeCount;

        @Schema(description = "预计帧数", example = "40000")
        private Long frameCount;

        @Schema(description = "包含的场景 ID 列表")
        private List<String> sceneIds;
    }
}