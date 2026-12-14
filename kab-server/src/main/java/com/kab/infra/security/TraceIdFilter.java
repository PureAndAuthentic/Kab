package com.kab.infra.security;

import com.kab.common.util.TraceIdHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 链路追踪过滤器：为每个请求生成/透传 traceId，并写入 MDC 与响应头。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3（响应体恒带 {@code traceId}）。
 *
 * <p>顺序：必须早于认证过滤器执行，保证认证失败的响应同样带有 traceId。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            TraceIdHolder.set(request.getHeader(TraceIdHolder.HEADER));
            String traceId = TraceIdHolder.current();
            response.setHeader(TraceIdHolder.HEADER, traceId);
            chain.doFilter(request, response);
        } finally {
            TraceIdHolder.clear();
        }
    }
}
