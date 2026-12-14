package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 模型版本 VO。
 */
@Data
@Schema(description = "模型版本")
public class ModelVersionVO {

    @Schema(description = "版本 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "版本号", example = "v3.1-abl07")
    private String versionNo;

    @Schema(description = "版本类型：C=外部制品 / D=内部训练", example = "C")
    private String versionType;

    @Schema(description = "版本名称", example = "YOLOv8 模型")
    private String name;

    @Schema(description = "框架", example = "PyTorch 2.1")
    private String framework;

    @Schema(description = "权重文件对象存储路径")
    private String weightsPath;

    @Schema(description = "SHA256 校验和", example = "a1b2c3d4...")
    private String sha256;

    @Schema(description = "超参 JSON")
    private String hyperparams;

    @Schema(description = "训练数据集版本 ID", example = "1")
    private Long sourceDatasetVersionId;

    @Schema(description = "训练任务引用")
    private String trainingJobRef;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;

    @Schema(description = "状态：ACTIVE / ARCHIVED", example = "ACTIVE")
    private String status;

    @Schema(description = "创建时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime updatedAt;
}