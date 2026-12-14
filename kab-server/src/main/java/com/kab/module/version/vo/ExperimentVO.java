package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 消融实验 VO。
 */
@Data
@Schema(description = "消融实验")
public class ExperimentVO {

    @Schema(description = "实验 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "消融分组", example = "abl-20261213-001")
    private String ablationGroup;

    @Schema(description = "组内序号", example = "1")
    private Integer seq;

    @Schema(description = "实验名称", example = "实验 1: v1.0 × YOLOv8 × prompt_v1")
    private String name;

    @Schema(description = "数据集版本 ID", example = "1")
    private Long datasetVersionId;

    @Schema(description = "模型版本 ID", example = "1")
    private Long modelVersionId;

    @Schema(description = "提示词版本 ID", example = "1")
    private Long promptVersionId;

    @Schema(description = "状态：PENDING / RUNNING / COMPARED / FAILED", example = "COMPARED")
    private String status;

    @Schema(description = "指标 JSON（map2d, map3d, idSwitch, oks, miou, attrAcc）")
    private String metricsJson;

    @Schema(description = "配置快照 JSON")
    private String configSnapshot;

    @Schema(description = "样本量", example = "100")
    private Integer sampleSize;

    @Schema(description = "创建时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime updatedAt;
}