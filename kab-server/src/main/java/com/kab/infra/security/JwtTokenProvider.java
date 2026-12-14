package com.kab.infra.security;

import com.kab.common.context.ProjectContext;
import com.kab.common.enums.ProjectRole;
import com.kab.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JWT 签发与解析。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.1（accessToken 2h + refreshToken 7d；
 * Claims：{@code sub}=userId、{@code pid}=projectId、{@code roles}=项目内角色数组、{@code jti}、{@code iat}、{@code exp}）。
 *
 * <p>刷新令牌使用独立的 {@code typ=refresh} 标记，防止把 refresh token 当 access token 使用。
 */
@Component
public class JwtTokenProvider {

    /** 访问令牌类型标记 */
    public static final String TYPE_ACCESS = "access";
    /** 刷新令牌类型标记 */
    public static final String TYPE_REFRESH = "refresh";

    private static final String CLAIM_PROJECT_ID = "pid";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_TYPE = "typ";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
        // JJWT 0.12.x: 根据密钥长度自动推断算法 (57 bytes >= 48 bytes => HS384)
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发访问令牌。
     *
     * @param userId    用户 ID
     * @param projectId 当前项目 ID，可为 null
     * @param roles     项目内角色
     * @return [令牌, jti]
     */
    public IssuedToken issueAccessToken(Long userId, Long projectId, Set<ProjectRole> roles) {
        return issue(userId, projectId, roles, TYPE_ACCESS, properties.getAccessTtl());
    }

    /**
     * 签发刷新令牌。
     *
     * @param userId    用户 ID
     * @param projectId 当前项目 ID，可为 null
     * @param roles     项目内角色
     * @return [令牌, jti]
     */
    public IssuedToken issueRefreshToken(Long userId, Long projectId, Set<ProjectRole> roles) {
        return issue(userId, projectId, roles, TYPE_REFRESH, properties.getRefreshTtl());
    }

    private IssuedToken issue(Long userId, Long projectId, Set<ProjectRole> roles, String type, Duration ttl) {
        Instant now = Instant.now();
        String jti = UUID.randomUUID().toString();
        List<String> roleNames = roles == null ? List.of()
                : roles.stream().map(Enum::name).collect(Collectors.toList());
        // JJWT 0.12.x: 根据 key 长度自动推断 HS384 (57 bytes >= 48 bytes)
        String token = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_PROJECT_ID, projectId)
                .claim(CLAIM_ROLES, roleNames)
                .claim(CLAIM_TYPE, type)
                .id(jti)
                .issuer(properties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
        return new IssuedToken(token, jti, now.plus(ttl));
    }

    /**
     * 解析并校验令牌。
     *
     * @param token 令牌字符串
     * @return 解析结果；签名/格式/过期等异常时返回 null
     */
    public ParsedToken parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Long userId = Long.valueOf(claims.getSubject());
            Number pid = claims.get(CLAIM_PROJECT_ID, Number.class);
            Long projectId = pid == null ? null : pid.longValue();
            List<?> rawRoles = claims.get(CLAIM_ROLES, List.class);
            Set<ProjectRole> roles = rawRoles == null ? Set.of() : rawRoles.stream()
                    .map(String::valueOf)
                    .map(r -> {
                        try {
                            return ProjectRole.valueOf(r);
                        } catch (IllegalArgumentException ignored) {
                            return null;
                        }
                    })
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toSet());
            String type = claims.get(CLAIM_TYPE, String.class);
            Date exp = claims.getExpiration();
            return new ParsedToken(userId, projectId, roles, claims.getId(), type, exp);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 由解析结果构建项目上下文。 */
    public ProjectContext toContext(ParsedToken parsed) {
        return new ProjectContext(parsed.userId(), parsed.projectId(), parsed.roles(), parsed.jti());
    }

    /**
     * 签发结果。
     *
     * @param token   令牌字符串
     * @param jti     令牌唯一标识（用于注销吊销）
     * @param expiresAt 过期时刻
     */
    public record IssuedToken(String token, String jti, Instant expiresAt) {
    }

    /**
     * 解析结果。
     *
     * @param userId    用户 ID
     * @param projectId 项目 ID
     * @param roles     角色集合
     * @param jti       令牌唯一标识
     * @param type      令牌类型（access/refresh）
     * @param expiresAt 过期时刻
     */
    public record ParsedToken(Long userId, Long projectId, Set<ProjectRole> roles, String jti, String type,
                              Date expiresAt) {
    }
}