package com.kab.infra.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 操作审计切面。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §4.2（{@code infra/audit}：审计 AOP、快照写入）、
 * docs/design/03.数据库设计.md §3.10（operation_log）。
 *
 * <p>原则：审计失败<b>不得</b>影响业务结果——写库异常只记录日志。
 * <p>改进：使用 {@link OperationLogService#logAsync} 异步写入，避免阻塞业务线程。
 */
@Aspect
@Component
public class AuditLogAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditLogAspect.class);

    /** 明细 JSON 最大长度，超出截断 */
    private static final int MAX_DETAIL_LENGTH = 4000;

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    public AuditLogAspect(OperationLogService operationLogService, ObjectMapper objectMapper) {
        this.operationLogService = operationLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        Object result = joinPoint.proceed();
        try {
            record(joinPoint, auditLog);
        } catch (Exception e) {
            log.error("提交审计日志异步任务失败 action={}：{}", auditLog.action(), e.getMessage(), e);
        }
        return result;
    }

    private void record(ProceedingJoinPoint joinPoint, AuditLog auditLog) {
        ProjectContext context = ProjectContextHolder.get();
        if (context == null || context.projectId() == null || context.userId() == null) {
            // 无项目上下文（如登录、公开接口）不记录项目级审计
            return;
        }
        Long resourceId = resolveResourceId(joinPoint);
        String detailJson = auditLog.recordArgs() ? serializeArgs(joinPoint) : null;
        String ipAddress = currentIp();

        // 异步写入，不阻塞业务
        operationLogService.logAsync(auditLog.action(), auditLog.resourceType(), resourceId, detailJson, getRequest())
                .exceptionally(ex -> {
                    log.warn("审计日志异步写入异常 action={}：{}", auditLog.action(), ex.getMessage());
                    return null;
                });
    }

    /** 资源 ID 取第一个 Long 类型入参。 */
    private Long resolveResourceId(ProceedingJoinPoint joinPoint) {
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof Long value) {
                return value;
            }
        }
        return null;
    }

    /** 序列化入参（排除 Servlet 相关对象），超出长度截断。 */
    private String serializeArgs(ProceedingJoinPoint joinPoint) {
        List<Object> args = new ArrayList<>();
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse) {
                continue;
            }
            args.add(arg);
        }
        try {
            String json = objectMapper.writeValueAsString(args);
            return json.length() > MAX_DETAIL_LENGTH ? json.substring(0, MAX_DETAIL_LENGTH) : json;
        } catch (Exception e) {
            return null;
        }
    }

    private HttpServletRequest getRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }

    private String currentIp() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
