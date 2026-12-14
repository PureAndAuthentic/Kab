package com.kab.common.enums;

/** 消融实验状态。设计依据：04 文档 §5.2（{@code experiment.status}，创建后全异步）。 */
public enum ExperimentStatus {
    PENDING,
    RUNNING,
    COMPARED,
    FAILED
}
