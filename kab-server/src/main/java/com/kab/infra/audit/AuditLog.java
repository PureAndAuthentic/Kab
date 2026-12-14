package com.kab.infra.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计注解（I3 审计日志横切能力）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.10（{@code operation_log} 表）、
 * docs/design/02.整体架构设计.md §4.2（{@code infra/audit}：审计 AOP、快照写入）。
 *
 * <p>标注在 Controller 方法上，由 {@link AuditLogAspect} 拦截并写入审计表。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    /** 动作名（如 {@code template.publish}） */
    String action();

    /** 资源类型（如 {@code template}） */
    String resourceType();

    /** 是否记录参数明细（默认记录，便于事后追溯） */
    boolean recordArgs() default true;
}
