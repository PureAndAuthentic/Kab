package com.kab.common.enums;

/** 数据集状态。设计依据：04 文档 §5.2（{@code dataset.status}）。 */
public enum DatasetStatus {
    CREATING,
    IMPORTING,
    READY,
    ARCHIVED
}
