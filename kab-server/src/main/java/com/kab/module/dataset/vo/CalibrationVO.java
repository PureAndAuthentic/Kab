package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 标定版本列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 calibrations GET 响应
 */
@Data
@Schema(description = "标定版本信息")
public class CalibrationVO {

    @Schema(description = "标定 ID", example = "1")
    private Long id;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "标定版本号", example = "v1")
    private String versionNo;

    @Schema(description = "来源 Episode ID", example = "10")
    private Long sourceEpisodeId;

    @Schema(description = "外参矩阵（4x4 JSON 数组）", example = "[[1,0,0,0],[0,1,0,0],[0,0,1,0],[0,0,0,1]]")
    private String extrinsicMatrix;

    @Schema(description = "时间偏移（秒）", example = "0.001")
    private BigDecimal timeOffsetSec;

    @Schema(description = "目标坐标系", example = "base_link")
    private String targetFrame;

    @Schema(description = "状态 VALID/DEPRECATED", example = "VALID")
    private String status;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;
}