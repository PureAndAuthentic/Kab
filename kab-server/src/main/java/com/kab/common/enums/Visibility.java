package com.kab.common.enums;

/**
 * 版本类资源可见性。
 *
 * <p>设计依据：04 文档 §2.3 数据级补充规则 3（PRIVATE 仅本人、PROJECT_SHARED 项目内、
 * CROSS_PROJECT_PUBLIC 跨项目可读）、{@code dataset_version.visibility} 等。
 */
public enum Visibility {
    PRIVATE,
    PROJECT_SHARED,
    CROSS_PROJECT_PUBLIC
}
