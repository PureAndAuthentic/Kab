package com.kab.module.importpipe.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 管道阶段进度 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 GET /import-tasks/{id}/progress
 */
@Data
@Schema(description = "管道阶段进度")
public class StageProgressVO {

    @Schema(description = "阶段代码", example = "MANIFEST_CHECK",
            allowableValues = {"MANIFEST_CHECK", "CALIBRATION", "ALIGNMENT",
                    "POINTCLOUD_CONVERT", "METADATA_WRITE", "SPLIT_ASSIGN"})
    private String code;

    @Schema(description = "阶段状态", example = "COMPLETED",
            allowableValues = {"PENDING", "RUNNING", "COMPLETED", "FAILED"})
    private String status;

    @Schema(description = "阶段进度 0-100", example = "100")
    private Integer progress;

    @Schema(description = "阶段错误信息（失败时）")
    private String errorMessage;
}