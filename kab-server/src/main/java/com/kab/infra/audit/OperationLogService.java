package com.kab.infra.audit;

import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import com.kab.module.account.mapper.UserMapper;
import com.kab.module.account.entity.UserEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;

/**
 * 操作审计日志服务（I3 审计日志模块）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.2（安全横切 I1+I3）、
 * docs/design/03.数据库设计.md §3.10（operation_log 表结构）、
 * docs/design/04.API接口设计.md §1.8（X-Trace-Id 透传）。
 *
 * <p>特性：
 * <ul>
 *   <li>异步写入（@Async），不阻塞业务主流程</li>
 *   <li>自动从 ProjectContext 获取 userId/projectId</li>
 *   <li>自动从请求头获取 X-Trace-Id 与 IP</li>
 *   <li>Redis 异常/写入失败不抛出异常（可用性优先），仅记录警告日志</li>
 * </ul>
 */
@Service
public class OperationLogService {

    private static final Logger log = LoggerFactory.getLogger(OperationLogService.class);

    private final OperationLogMapper operationLogMapper;
    private final StringRedisTemplate redisTemplate;
    private final UserMapper userMapper;

    public OperationLogService(OperationLogMapper operationLogMapper,
                               StringRedisTemplate redisTemplate,
                               UserMapper userMapper) {
        this.operationLogMapper = operationLogMapper;
        this.redisTemplate = redisTemplate;
        this.userMapper = userMapper;
    }

    /**
     * 记录操作日志（异步）。
     *
     * @param action       动作标识（如 {@code template_version.publish}）
     * @param resourceType 资源类型（如 {@code template_version}）
     * @param resourceId   资源 ID，可为 null
     * @param detailJson   明细 JSON，可为 null
     * @param request      HTTP 请求（用于提取 IP、TraceId），可为 null
     */
    @Async("kabAsyncExecutor")
    public CompletableFuture<Void> logAsync(String action, String resourceType, Long resourceId,
                                            String detailJson, HttpServletRequest request) {
        return CompletableFuture.runAsync(() -> {
            try {
                doLog(action, resourceType, resourceId, detailJson, request);
            } catch (Exception e) {
                // 审计失败不影响主流程，仅记录警告
                log.warn("审计日志写入失败 action={} resourceType={} resourceId={}：{}",
                        action, resourceType, resourceId, e.getMessage());
            }
        });
    }

    /**
     * 记录操作日志（同步，用于关键路径需确保落库的场景）。
     */
    public void logSync(String action, String resourceType, Long resourceId,
                        String detailJson, HttpServletRequest request) {
        doLog(action, resourceType, resourceId, detailJson, request);
    }

    private void doLog(String action, String resourceType, Long resourceId,
                       String detailJson, HttpServletRequest request) {
        ProjectContext context = ProjectContextHolder.get();
        Long userId = context != null ? context.userId() : extractUserIdFromRequest(request);
        Long projectId = context != null ? context.projectId() : null;

        if (userId == null) {
            // 完全匿名请求（如登录接口），不记录审计或仅记录基础信息
            return;
        }

        OperationLogEntity entity = new OperationLogEntity();
        entity.setProjectId(projectId);
        entity.setUserId(userId);
        entity.setAction(action);
        entity.setResourceType(resourceType);
        entity.setResourceId(resourceId);
        entity.setDetailJson(detailJson);
        entity.setIpAddress(extractIp(request));
        entity.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));

        try {
            operationLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("审计日志入库失败：{}", e.getMessage());
        }
    }

    private Long extractUserIdFromRequest(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String traceId = request.getHeader("X-Trace-Id");
        if (traceId != null && !traceId.isBlank()) {
            // 可尝试从 Redis 反查 traceId -> userId（若在登录时登记）
            String cached = redisTemplate.opsForValue().get("trace:" + traceId);
            if (cached != null) {
                try {
                    return Long.valueOf(cached);
                } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }

    private String extractIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isBlank()) {
            return ip;
        }
        return request.getRemoteAddr();
    }

    /**
     * 登记 traceId -> userId 映射（登录成功后调用，TTL 24h）。
     */
    public void registerTraceId(String traceId, Long userId) {
        if (traceId != null && userId != null) {
            try {
                redisTemplate.opsForValue().set("trace:" + traceId, String.valueOf(userId), java.time.Duration.ofHours(24));
            } catch (Exception e) {
                log.debug("注册 traceId 映射失败：{}", e.getMessage());
            }
        }
    }
}