package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 实验矩阵对比 VO。
 */
@Data
@Schema(description = "实验矩阵对比")
public class ExperimentMatrixVO {

    @Schema(description = "列定义（指标名）", example = "[\"map2d\", \"map3d\", \"idSwitch\", \"oks\", \"miou\", \"attrAcc\"]")
    private List<String> columns;

    @Schema(description = "行数据（每行为一个实验）")
    private List<Row> rows;

    @Data
    @Schema(description = "矩阵行")
    public static class Row {
        @Schema(description = "实验 ID", example = "1")
        private Long experimentId;

        @Schema(description = "消融分组", example = "abl-20261213-001")
        private String ablationGroup;

        @Schema(description = "组内序号", example = "1")
        private Integer seq;

        @Schema(description = "实验名称", example = "实验 1")
        private String name;

        @Schema(description = "数据集版本号", example = "v1.0-exp042")
        private String datasetVersionNo;

        @Schema(description = "模型版本号", example = "v3.1-abl07")
        private String modelVersionNo;

        @Schema(description = "提示词版本号", example = "v2.0")
        private String promptVersionNo;

        @Schema(description = "指标值映射")
        private Map<String, Double> metrics;

        @Schema(description = "各指标是否为最优")
        private Map<String, Boolean> bestFlags;

        @Schema(description = "状态", example = "COMPARED")
        private String status;
    }
}