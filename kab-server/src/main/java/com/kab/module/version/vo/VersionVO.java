package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 统一版本视图 VO（用于 GET /versions）。
 */
@Data
@Schema(description = "统一版本视图")
public class VersionVO {

    @Schema(description = "版本 ID", example = "1")
    private Long id;

    @Schema(description = "版本类型：A=数据集导入快照 / B=数据集标注切片 / C=模型外部制品 / D=模型内部训练 / E=提示词", example = "A")
    private String type;

    @Schema(description = "版本号", example = "v1.0-exp042")
    private String versionNo;

    @Schema(description = "版本名称", example = "v1.0 导入快照")
    private String name;

    @Schema(description = "状态：ACTIVE / ARCHIVED", example = "ACTIVE")
    private String status;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;

    @Schema(description = "关联数据集 ID（A/B 类）", example = "1")
    private Long datasetId;

    @Schema(description = "模型框架（C/D 类）", example = "PyTorch 2.1")
    private String framework;

    @Schema(description = "创建时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime createdAt;
}