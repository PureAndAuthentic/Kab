package com.kab.common.enums;

/**
 * 项目内角色。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.2（OWNER/ADMIN/ANNOTATOR/REVIEWER/QC_INSPECTOR）、
 * {@code project_member.role} 的 DB 枚举。
 */
public enum ProjectRole {

    /** 项目拥有者（项目内全量管理权限） */
    OWNER,
    /** 项目管理员（项目内全量管理权限） */
    ADMIN,
    /** 标注员（任务池、标注、草稿、提交） */
    ANNOTATOR,
    /** 审核员（审核队列、通过/驳回） */
    REVIEWER,
    /** 质检员（质检队列、判定、回流确认） */
    QC_INSPECTOR;

    /** Spring Security 权限名：{@code ROLE_XXX} */
    public String authority() {
        return "ROLE_" + name();
    }
}
