package com.kab.common.context;

import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;

/**
 * 项目上下文持有者（ThreadLocal）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.2（安全横切 I1：ProjectContext 注入）、
 * §4.2（{@code common/context} 目录约定）。
 *
 * <p>生命周期：由 JWT 认证过滤器在请求进入时写入、在请求结束时清理；
 * 异步线程池中的任务<b>不</b>自动继承上下文，需显式传递。
 */
public final class ProjectContextHolder {

    private static final ThreadLocal<ProjectContext> HOLDER = new ThreadLocal<>();

    private ProjectContextHolder() {
    }

    /** 写入上下文。 */
    public static void set(ProjectContext context) {
        HOLDER.set(context);
    }

    /** 获取上下文，未认证时返回 null。 */
    public static ProjectContext get() {
        return HOLDER.get();
    }

    /** 获取上下文，未认证时抛出 10002。 */
    public static ProjectContext require() {
        ProjectContext ctx = HOLDER.get();
        if (ctx == null || !ctx.authenticated()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return ctx;
    }

    /** 当前用户 ID，未认证时抛出 10002。 */
    public static Long currentUserId() {
        return require().userId();
    }

    /** 当前项目 ID；未选择项目时抛出 10002。 */
    public static Long currentProjectId() {
        Long projectId = require().projectId();
        if (projectId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "当前令牌未绑定项目上下文");
        }
        return projectId;
    }

    /** 清理上下文（必须在请求结束时调用，避免线程复用串号）。 */
    public static void clear() {
        HOLDER.remove();
    }
}
