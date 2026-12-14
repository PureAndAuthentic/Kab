package com.kab.module.importpipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 创建导入任务请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /import-tasks
 */
@Data
@Schema(description = "创建导入任务请求")
public class ImportTaskCreateDTO {

    @NotNull(message = "数据集 ID 不能为空")
    @Schema(description = "数据集 ID（须处于 CREATING 状态）", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long datasetId;

    @NotNull(message = "资产 ID 列表不能为空")
    @Size(min = 1, message = "至少需要一个资产")
    @Schema(description = "资产 ID 列表（manifest.zip 等）", example = "[1, 2]", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> assetIds;
}