package com.kab.module.dataset.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 标定版本创建请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 calibrations POST
 */
@Data
@Schema(description = "标定版本创建请求")
public class CalibrationDTO {

    @Schema(description = "标定版本号", example = "v1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "标定版本号不能为空")
    @Size(max = 32, message = "标定版本号长度不能超过 32")
    private String versionNo;

    @Schema(description = "来源 Episode ID（可选）", example = "10")
    private Long sourceEpisodeId;

    @Schema(description = "外参矩阵（4x4 JSON 数组）", example = "[[1,0,0,0],[0,1,0,0],[0,0,1,0],[0,0,0,1]]", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "外参矩阵不能为空")
    private String extrinsicMatrix;

    @Schema(description = "时间偏移（秒）", example = "0.001")
    private BigDecimal timeOffsetSec;

    @Schema(description = "目标坐标系", example = "base_link")
    @Size(max = 64, message = "目标坐标系长度不能超过 64")
    private String targetFrame;
}