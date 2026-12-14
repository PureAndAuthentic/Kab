package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 切分列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 splits GET 响应
 */
@Data
@Schema(description = "切分信息")
public class SplitVO {

    @Schema(description = "切分 ID", example = "1")
    private Long id;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "切分名 TRAIN/VAL/TEST", example = "TRAIN")
    private String splitName;

    @Schema(description = "切分类型 RATIO/MANUAL", example = "RATIO")
    private String splitType;

    @Schema(description = "比例", example = "0.8")
    private BigDecimal ratio;

    @Schema(description = "Episode 数量", example = "80")
    private Integer episodeCount;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;
}