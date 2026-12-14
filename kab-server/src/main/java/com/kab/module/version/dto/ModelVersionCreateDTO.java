package com.kab.module.version.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建模型版本请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10 POST /model-versions
 */
@Data
@Schema(description = "创建模型版本请求")
public class ModelVersionCreateDTO {

    @NotBlank(message = "版本类型不能为空")
    @Schema(description = "版本类型：C=外部制品 / D=内部训练", example = "C", requiredMode = Schema.RequiredMode.REQUIRED)
    private String versionType;

    @NotBlank(message = "版本名称不能为空")
    @Size(max = 128, message = "版本名称长度不能超过 128")
    @Schema(description = "版本名称", example = "YOLOv8 模型", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "框架", example = "PyTorch 2.1", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String framework;

    @Schema(description = "权重文件对象存储路径", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String weightsPath;

    @Schema(description = "SHA256 校验和（64 位十六进制）", example = "a1b2c3d4...", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String sha256;

    @Schema(description = "超参 JSON", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String hyperparams;

    @Schema(description = "训练数据集版本 ID（D 类必填）", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private Long sourceDatasetVersionId;

    @Schema(description = "训练任务引用（D 类）", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String trainingJobRef;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;
}