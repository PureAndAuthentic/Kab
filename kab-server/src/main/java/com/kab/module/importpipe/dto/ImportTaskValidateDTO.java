package com.kab.module.importpipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 导入任务校验修复请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /import-tasks/{id}/validate
 */
@Data
@Schema(description = "导入任务校验修复请求")
public class ImportTaskValidateDTO {

    @NotNull(message = "修复动作列表不能为空")
    @Size(min = 1, message = "至少需要一个修复动作")
    @Schema(description = "修复动作列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<FixActionDTO> fixActions;

    @Data
    @Schema(description = "修复动作")
    public static class FixActionDTO {

        @NotNull(message = "修复类型不能为空")
        @Schema(description = "修复类型", example = "USE_DATASET_CALIBRATION", requiredMode = Schema.RequiredMode.REQUIRED,
                allowableValues = {"USE_DATASET_CALIBRATION", "IGNORE_MISSING_CALIBRATION", "SKIP_EPISODE", "OVERRIDE_FRAME_RATE"})
        private String type; // USE_DATASET_CALIBRATION / IGNORE_MISSING_CALIBRATION / SKIP_EPISODE / OVERRIDE_FRAME_RATE

        @Schema(description = "关联 Episode ID（可选，针对特定 episode 的修复）")
        private Long episodeId;

        @Schema(description = "扩展参数")
        private java.util.Map<String, Object> params;
    }
}