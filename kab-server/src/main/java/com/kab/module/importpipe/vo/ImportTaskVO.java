package com.kab.module.importpipe.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 导入任务响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 import-tasks 接口
 */
@Data
@Schema(description = "导入任务详情")
public class ImportTaskVO {

    @Schema(description = "导入任务 ID", example = "1")
    private Long id;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "项目 ID", example = "2")
    private Long projectId;

    @Schema(description = "主资产 ID（兼容旧字段，多资产请看 assetIds）", example = "1")
    private Long assetId;

    @Schema(description = "关联资产 ID 列表")
    private List<Long> assetIds;

    @Schema(description = "任务状态", example = "PENDING",
            allowableValues = {"PENDING", "MANIFEST_CHECK", "CALIBRATION", "ALIGNMENT",
                    "POINTCLOUD_CONVERT", "METADATA_WRITE", "SPLIT_ASSIGN", "DONE", "FAILED", "PARTIAL_FAILED"})
    private String status;

    @Schema(description = "进度 0-100", example = "50")
    private Integer progress;

    @Schema(description = "总 Episode 数", example = "100")
    private Integer totalEpisodes;

    @Schema(description = "已处理 Episode 数", example = "50")
    private Integer processedEpisodes;

    @Schema(description = "错误日志")
    private String errorLog;

    @Schema(description = "阶段进度详情")
    private List<StageProgressVO> stages;

    @Schema(description = "校验结论（errors/warnings）")
    private Map<String, Object> validationResult;

    @Schema(description = "切分预览分布")
    private Map<String, Object> splitPreview;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "开始时间", example = "2026-12-11T08:00:00Z")
    private OffsetDateTime startedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "完成时间", example = "2026-12-11T08:30:00Z")
    private OffsetDateTime finishedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "创建时间", example = "2026-12-11T08:00:00Z")
    private OffsetDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "更新时间", example = "2026-12-11T08:00:00Z")
    private OffsetDateTime updatedAt;
}