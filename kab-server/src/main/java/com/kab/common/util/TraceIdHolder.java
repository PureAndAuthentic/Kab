package com.kab.common.util;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * 链路追踪 ID 持有者。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3（响应体恒带 {@code traceId}），
 * 与 {@code common/api/Result} 配合使用；日志侧写入 SLF4J MDC，便于按 traceId 检索。
 */
public final class TraceIdHolder {

    /** MDC 中的键名。 */
    public static final String MDC_KEY = "traceId";

    /** 请求头名：客户端可传入以便跨服务透传。 */
    public static final String HEADER = "X-Trace-Id";

    private TraceIdHolder() {
    }

    /** 获取当前 traceId；无则生成一个（保证响应体中该字段恒非空）。 */
    public static String current() {
        String traceId = MDC.get(MDC_KEY);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
            MDC.put(MDC_KEY, traceId);
        }
        return traceId;
    }

    /** 设置 traceId。 */
    public static void set(String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_KEY, traceId);
        }
    }

    /** 清理。 */
    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
