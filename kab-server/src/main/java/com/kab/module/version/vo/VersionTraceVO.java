package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 版本血缘追踪 VO。
 */
@Data
@Schema(description = "版本血缘追踪结果")
public class VersionTraceVO {

    @Schema(description = "节点列表")
    private List<Node> nodes;

    @Schema(description = "边列表")
    private List<Edge> edges;

    @Data
    @Schema(description = "血缘图节点")
    public static class Node {
        @Schema(description = "节点 ID（版本/实验 ID）", example = "1")
        private Long id;

        @Schema(description = "节点类型：DATASET / MODEL / PROMPT / EXPERIMENT", example = "DATASET")
        private String type;

        @Schema(description = "版本号/实验名称", example = "v1.0-exp042")
        private String label;

        @Schema(description = "状态", example = "ACTIVE")
        private String status;
    }

    @Data
    @Schema(description = "血缘图边")
    public static class Edge {
        @Schema(description = "源节点 ID", example = "1")
        private Long source;

        @Schema(description = "目标节点 ID", example = "2")
        private Long target;

        @Schema(description = "关系类型：DATA_DERIVED / MODEL_TRAINED / PROMPT_APPLIED / ABLATION_COMPARED / REFLOW_GENERATED", example = "ABLATION_COMPARED")
        private String relationType;
    }
}