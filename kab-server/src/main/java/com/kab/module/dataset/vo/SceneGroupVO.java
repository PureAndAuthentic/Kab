package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 场景组列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets/{id}/scenes GET 响应
 */
@Data
@Schema(description = "场景组信息")
public class SceneGroupVO {

    @Schema(description = "场景组 ID", example = "1")
    private Long id;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "场景 ID", example = "scene_001")
    private String sceneId;

    @Schema(description = "Episode 数量", example = "10")
    private Integer episodeCount;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;
}