package com.kab.module.dataset.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

/**
 * 数据集创建/更新请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets POST/PUT
 */
@Data
@Schema(description = "数据集创建/更新请求")
public class DatasetDTO {

    @Schema(description = "数据集名称", example = "GraspNet v1.0", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "数据集名称不能为空")
    @Size(max = 128, message = "数据集名称长度不能超过 128")
    private String name;

    @Schema(description = "描述", example = "机器人抓取数据集")
    @Size(max = 512, message = "描述长度不能超过 512")
    private String description;

    @Schema(description = "绑定的模板版本 ID（须为 PUBLISHED 状态）", example = "5", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "模板版本 ID 不能为空")
    private Long templateVersionId;

    @Schema(description = "切分配置：RATIO 类型时包含 ratio，MANUAL 类型时包含 manualEpisodeIds", example = "{\"splitType\": \"RATIO\", \"ratio\": 0.8}")
    private Map<String, Object> splitConfig;
}