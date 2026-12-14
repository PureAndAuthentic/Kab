package com.kab.infra.security;

import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ProjectRole;
import com.kab.infra.cache.RedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器：解析 Bearer 令牌 → 建立安全上下文与项目上下文。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.1（请求头 {@code Authorization: Bearer <accessToken>}；
 * 令牌中的 projectId 优先）、docs/design/02.整体架构设计.md §2.2（安全横切 I1）。
 *
 * <p>注销吊销：访问令牌的 jti 写入 Redis 黑名单后，即使未过期也不再放行。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final StringRedisTemplate redisTemplate;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, StringRedisTemplate redisTemplate) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        log.debug("JWT Filter - URI: {}, Token present: {}", request.getRequestURI(), token != null);
        if (token != null && !token.isBlank()) {
            authenticate(token, request);
        }
        try {
            chain.doFilter(request, response);
        } finally {
            // 请求结束必须清理，避免线程池复用导致上下文串号
            ProjectContextHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(String token, HttpServletRequest request) {
        log.debug("JWT Filter - Attempting to parse token: {}...", token.substring(0, Math.min(20, token.length())));
        JwtTokenProvider.ParsedToken parsed = jwtTokenProvider.parse(token);
        if (parsed == null) {
            log.debug("JWT Filter - Token parse returned null");
            return;
        }
        log.debug("JWT Filter - Parsed: userId={}, projectId={}, type={}, roles={}", parsed.userId(), parsed.projectId(), parsed.type(), parsed.roles());
        if (!JwtTokenProvider.TYPE_ACCESS.equals(parsed.type())) {
            log.debug("JWT Filter - Not access token type: {}", parsed.type());
            return;
        }
        if (isRevoked(parsed.jti())) {
            log.debug("JWT Filter - Token revoked: {}", parsed.jti());
            return;
        }
        ProjectContext context = jwtTokenProvider.toContext(parsed);
        ProjectContextHolder.set(context);

        List<SimpleGrantedAuthority> authorities = parsed.roles().stream()
                .map(ProjectRole::authority)
                .map(SimpleGrantedAuthority::new)
                .toList();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(context, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        log.debug("JWT Filter - Authentication set for userId: {}", parsed.userId());
    }

    /** 令牌是否已被注销吊销。Redis 异常时按“未吊销”处理并记录日志（可用性优先）。 */
    private boolean isRevoked(String jti) {
        if (jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeys.revokedJti(jti)));
        } catch (Exception e) {
            log.warn("检查令牌吊销状态失败（Redis 异常）：{}", e.getMessage());
            return false;
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
