package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 数据集版本 VO。
 */
@Data
@Schema(description = "数据集版本")
public class DatasetVersionVO {

    @Schema(description = "版本 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "版本号", example = "v1.0-exp042")
    private String versionNo;

    @Schema(description = "版本类型：A=导入快照 / B=标注切片", example = "A")
    private String versionType;

    @Schema(description = "版本名称", example = "v1.0 导入快照")
    private String name;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "模板版本 ID", example = "1")
    private Long templateVersionId;

    @Schema(description = "标定 ID", example = "1")
    private Long calibrationId;

    @Schema(description = "切分 ID", example = "1")
    private Long splitId;

    @Schema(description = "Episode 数量", example = "100")
    private Integer episodeCount;

    @Schema(description = "Frame 数量", example = "10000")
    private Integer frameCount;

    @Schema(description = "场景数量", example = "10")
    private Integer sceneCount;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;

    @Schema(description = "状态：ACTIVE / ARCHIVED", example = "ACTIVE")
    private String status;

    @Schema(description = "回流溯源 ID", example = "1")
    private Long reflowTraceId;

    @Schema(description = "创建时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime updatedAt;
}