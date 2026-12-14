package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 数据集列表/详情 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets GET 响应
 */
@Data
@Schema(description = "数据集信息")
public class DatasetVO {

    @Schema(description = "数据集 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "数据集名称", example = "GraspNet v1.0")
    private String name;

    @Schema(description = "描述", example = "机器人抓取数据集")
    private String description;

    @Schema(description = "绑定的模板版本 ID", example = "5")
    private Long templateVersionId;

    @Schema(description = "状态 CREATING/IMPORTING/READY/ARCHIVED", example = "READY")
    private String status;

    @Schema(description = "Episode 总数", example = "100")
    private Integer episodeCount;

    @Schema(description = "帧总数", example = "50000")
    private Integer frameCount;

    @Schema(description = "切分配置", example = "{\"splitType\": \"RATIO\", \"ratio\": 0.8}")
    private Map<String, Object> splitConfig;

    @Schema(description = "创建时间", example = "2026-01-10T10:00:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-01-15T14:30:00Z")
    private LocalDateTime updatedAt;

    // 详情接口额外返回的统计信息
    @Schema(description = "场景数", example = "10")
    private Integer sceneCount;

    @Schema(description = "切分分布", example = "{\"TRAIN\": 80, \"VAL\": 10, \"TEST\": 10}")
    private Map<String, Integer> splitDistribution;

    @Schema(description = "导入任务状态统计", example = "{\"DONE\": 5, \"FAILED\": 1}")
    private Map<String, Integer> importTaskStatus;
}