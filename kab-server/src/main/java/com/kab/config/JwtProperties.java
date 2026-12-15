package com.kab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * JWT 与刷新令牌 Cookie 配置。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.1（accessToken 2h + refreshToken 7d）、
 * docs/design/02.整体架构设计.md §1.1（鉴权载体：access token 存内存，refresh token 存
 * HttpOnly + Secure + SameSite Cookie）。
 */
@ConfigurationProperties(prefix = "kab.jwt")
public class JwtProperties {

    /** HMAC 签名密钥（HS256），长度不少于 32 字节；生产环境必须通过环境变量覆盖 */
    private String secret = "kab-dev-only-jwt-secret-key-please-override-in-production";

    /** 签发者 */
    private String issuer = "kab-server";

    /** 访问令牌有效期 */
    private Duration accessTtl = Duration.ofHours(2);

    /** 刷新令牌有效期 */
    private Duration refreshTtl = Duration.ofDays(7);

    /** 刷新令牌 Cookie 名称 */
    private String refreshCookieName = "kab_refresh_token";

    /** 刷新令牌 Cookie 路径（所有 API 接口均需携带以便静默刷新） */
    private String refreshCookiePath = "/api/v1/";

    /** 刷新令牌 Cookie 是否加 Secure（生产 HTTPS 必须为 true） */
    private boolean refreshCookieSecure = false;

    /** 刷新令牌 Cookie 的 SameSite 策略 */
    private String refreshCookieSameSite = "Lax";

    /**
     * 是否在响应体中返回刷新令牌。
     *
     * <p>默认 false：刷新令牌只通过 HttpOnly Cookie 下发（02 文档决策 D1）；
     * 置为 true 可兼容 04 文档 §3.1 中“响应体含 refreshToken”的形态（非浏览器客户端场景）。
     */
    private boolean exposeRefreshTokenInBody = false;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public Duration getAccessTtl() {
        return accessTtl;
    }

    public void setAccessTtl(Duration accessTtl) {
        this.accessTtl = accessTtl;
    }

    public Duration getRefreshTtl() {
        return refreshTtl;
    }

    public void setRefreshTtl(Duration refreshTtl) {
        this.refreshTtl = refreshTtl;
    }

    public String getRefreshCookieName() {
        return refreshCookieName;
    }

    public void setRefreshCookieName(String refreshCookieName) {
        this.refreshCookieName = refreshCookieName;
    }

    public String getRefreshCookiePath() {
        return refreshCookiePath;
    }

    public void setRefreshCookiePath(String refreshCookiePath) {
        this.refreshCookiePath = refreshCookiePath;
    }

    public boolean isRefreshCookieSecure() {
        return refreshCookieSecure;
    }

    public void setRefreshCookieSecure(boolean refreshCookieSecure) {
        this.refreshCookieSecure = refreshCookieSecure;
    }

    public String getRefreshCookieSameSite() {
        return refreshCookieSameSite;
    }

    public void setRefreshCookieSameSite(String refreshCookieSameSite) {
        this.refreshCookieSameSite = refreshCookieSameSite;
    }

    public boolean isExposeRefreshTokenInBody() {
        return exposeRefreshTokenInBody;
    }

    public void setExposeRefreshTokenInBody(boolean exposeRefreshTokenInBody) {
        this.exposeRefreshTokenInBody = exposeRefreshTokenInBody;
    }
}
