package com.kab.module.version.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 创建消融实验请求 DTO（矩阵全排列）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.11 POST /experiments
 */
@Data
@Schema(description = "创建消融实验请求（矩阵全排列）")
public class ExperimentCreateDTO {

    @NotBlank(message = "消融分组不能为空")
    @Size(max = 64, message = "消融分组长度不能超过 64")
    @Schema(description = "消融分组", example = "abl-20261213-001", requiredMode = Schema.RequiredMode.REQUIRED)
    private String ablationGroup;

    @NotNull(message = "数据集版本 ID 列表不能为空")
    @Size(min = 1, message = "至少需要一个数据集版本")
    @Schema(description = "数据集版本 ID 列表", example = "[1, 2]", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> datasetVersionIds;

    @NotNull(message = "模型版本 ID 列表不能为空")
    @Size(min = 1, message = "至少需要一个模型版本")
    @Schema(description = "模型版本 ID 列表", example = "[1, 2]", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> modelVersionIds;

    @Schema(description = "提示词版本 ID 列表（可选）", example = "[1]")
    private List<Long> promptVersionIds;

    @Schema(description = "样本量")
    private Integer sampleSize;

    @Schema(description = "配置快照 JSON")
    private String configSnapshot;
}