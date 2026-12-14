package com.kab.common.context;

import com.kab.common.enums.ProjectRole;

import java.util.Set;

/**
 * 项目上下文：当前请求的用户、项目与项目内角色。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.1（JWT 携带项目上下文，令牌中的 projectId 优先，
 * 请求参数不得指定其他项目）、docs/design/02.整体架构设计.md §2.2（安全横切 I1：
 * ProjectContext 注入 + 数据级 project_id 过滤）。
 *
 * @param userId    当前用户 ID
 * @param projectId 当前项目 ID；未选择项目时为 null
 * @param roles     项目内角色集合（OWNER/ADMIN/ANNOTATOR/REVIEWER/QC_INSPECTOR）
 * @param jti       当前访问令牌的 jti（注销时用于吊销）
 */
public record ProjectContext(Long userId, Long projectId, Set<ProjectRole> roles, String jti) {

    /** 是否已认证（userId 非空）。 */
    public boolean authenticated() {
        return userId != null;
    }

    /** 是否具备指定角色。 */
    public boolean hasRole(ProjectRole role) {
        return roles != null && roles.contains(role);
    }

    /** 是否为项目管理员（OWNER 或 ADMIN）。 */
    public boolean isProjectAdmin() {
        return hasRole(ProjectRole.OWNER) || hasRole(ProjectRole.ADMIN);
    }

    /**
     * 获取项目 ID，若未选择项目则抛出异常。
     *
     * @return 当前项目 ID
     * @throws BizException 未选择项目时抛出
     */
    public Long requireProjectId() {
        if (projectId == null) {
            throw new com.kab.common.exception.BizException(
                    com.kab.common.enums.ErrorCode.FORBIDDEN, "未选择项目，请先切换项目上下文");
        }
        return projectId;
    }
}
