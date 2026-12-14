package com.kab.module.dataset.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 切分生成/重新生成请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 splits POST
 */
@Data
@Schema(description = "切分生成/重新生成请求")
public class SplitDTO {

    @Schema(description = "切分类型 RATIO/MANUAL", example = "RATIO", requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"RATIO", "MANUAL"})
    @NotNull(message = "切分类型不能为空")
    private String splitType;

    @Schema(description = "比例（RATIO 类型必填，0.00-1.00）", example = "0.8")
    @DecimalMin(value = "0.00", message = "比例不能小于 0.00")
    @DecimalMax(value = "1.00", message = "比例不能大于 1.00")
    private BigDecimal ratio;

    @Schema(description = "手动指定的 Episode ID 列表（MANUAL 类型必填）")
    private List<Long> manualEpisodeIds;
}