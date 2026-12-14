package com.kab.module.version.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建数据集版本请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10 POST /dataset-versions
 */
@Data
@Schema(description = "创建数据集版本请求")
public class DatasetVersionCreateDTO {

    @NotNull(message = "数据集 ID 不能为空")
    @Schema(description = "数据集 ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long datasetId;

    @Schema(description = "版本类型：A=导入快照 / B=标注切片", example = "A")
    private String versionType = "A";

    @Size(max = 128, message = "版本名称长度不能超过 128")
    @Schema(description = "版本名称", example = "v1.0 导入快照")
    private String name;

    @Schema(description = "模板版本 ID")
    private Long templateVersionId;

    @Schema(description = "标定 ID")
    private Long calibrationId;

    @Schema(description = "切分 ID")
    private Long splitId;

    @Min(value = 0, message = "Episode 数不能为负")
    @Schema(description = "Episode 数量", example = "100")
    @JsonProperty("episodeCount")
    private Integer episodeCount;

    @Min(value = 0, message = "帧数不能为负")
    @Schema(description = "Frame 数量", example = "10000")
    @JsonProperty("frameCount")
    private Integer frameCount;

    @Min(value = 0, message = "场景数不能为负")
    @Schema(description = "场景数量", example = "10")
    @JsonProperty("sceneCount")
    private Integer sceneCount;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;
}