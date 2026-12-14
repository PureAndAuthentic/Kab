package com.kab.infra.security.controller;

import com.kab.common.api.Result;
import com.kab.config.JwtProperties;
import com.kab.infra.security.dto.LoginRequest;
import com.kab.infra.security.dto.RefreshTokenRequest;
import com.kab.infra.security.dto.SwitchProjectRequest;
import com.kab.infra.security.service.AuthService;
import com.kab.infra.security.vo.AuthTokenVO;
import com.kab.infra.security.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口（I1 认证授权）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1（端点、权限与错误码）、
 * §2.1（令牌结构与刷新令牌 Cookie）。
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "I1-认证授权", description = "登录、刷新、注销、切换项目与当前用户")
public class AuthController {

    private final AuthService authService;
    private final JwtProperties jwtProperties;

    public AuthController(AuthService authService, JwtProperties jwtProperties) {
        this.authService = authService;
        this.jwtProperties = jwtProperties;
    }

    @Operation(summary = "登录", description = "邀请制账号登录，返回访问令牌与当前用户信息（刷新令牌写入 HttpOnly Cookie）")
    @PostMapping("/login")
    public Result<AuthTokenVO> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthService.IssuedSession session = authService.login(request);
        writeRefreshCookie(response, session.refreshToken());
        return Result.ok(toVo(session));
    }

    @Operation(summary = "刷新令牌", description = "使用 HttpOnly Cookie 或请求体中的刷新令牌换取新的访问令牌")
    @PostMapping("/refresh")
    public Result<AuthTokenVO> refresh(@RequestBody(required = false) RefreshTokenRequest request,
                                       @CookieValue(name = "${kab.jwt.refresh-cookie-name}", required = false)
                                       String cookieToken,
                                       HttpServletResponse response) {
        String token = cookieToken != null && !cookieToken.isBlank()
                ? cookieToken
                : (request == null ? null : request.getRefreshToken());
        AuthService.IssuedSession session = authService.refresh(token);
        writeRefreshCookie(response, session.refreshToken());
        return Result.ok(toVo(session));
    }

    @Operation(summary = "注销", description = "吊销当前访问令牌与刷新令牌（幂等）")
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestBody(required = false) RefreshTokenRequest request,
                                @CookieValue(name = "${kab.jwt.refresh-cookie-name}", required = false)
                                String cookieToken,
                                HttpServletResponse response) {
        String accessToken = null;
        if (authorization != null && authorization.startsWith("Bearer ")) {
            accessToken = authorization.substring("Bearer ".length()).trim();
        }
        String refresh = cookieToken != null && !cookieToken.isBlank()
                ? cookieToken
                : (request == null ? null : request.getRefreshToken());
        authService.logout(accessToken, refresh);
        clearRefreshCookie(response);
        return Result.ok();
    }

    @Operation(summary = "切换项目", description = "校验目标项目成员有效后重签令牌")
    @PostMapping("/switch-project")
    public Result<AuthTokenVO> switchProject(@Valid @RequestBody SwitchProjectRequest request,
                                              HttpServletResponse response) {
        AuthService.IssuedSession session = authService.switchProject(request.getProjectId());
        writeRefreshCookie(response, session.refreshToken());
        return Result.ok(toVo(session));
    }

    @Operation(summary = "当前用户", description = "返回当前用户信息与所属项目列表（含角色）")
    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.ok(authService.me());
    }

    /* ==================== 内部方法 ==================== */

    /** 刷新令牌默认只进 Cookie，响应体按配置决定是否返回（见 JwtProperties）。 */
    private AuthTokenVO toVo(AuthService.IssuedSession session) {
        String refreshToken = jwtProperties.isExposeRefreshTokenInBody() ? session.refreshToken() : null;
        return new AuthTokenVO(session.accessToken(), refreshToken, session.user());
    }

    /**
     * 写入刷新令牌 Cookie。
     *
     * <p>设计依据：02 文档决策 D1（refresh token 存 HttpOnly + Secure + SameSite Cookie）。
     * 开发环境为 HTTP，故 Secure 由配置控制（生产必须为 true）。
     */
    private void writeRefreshCookie(HttpServletResponse response, String refreshToken) {
        if (refreshToken == null) {
            return;
        }
        Cookie cookie = new Cookie(jwtProperties.getRefreshCookieName(), refreshToken);
        cookie.setPath(jwtProperties.getRefreshCookiePath());
        cookie.setHttpOnly(true);
        cookie.setSecure(jwtProperties.isRefreshCookieSecure());
        cookie.setMaxAge((int) jwtProperties.getRefreshTtl().toSeconds());
        response.addCookie(cookie);
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(jwtProperties.getRefreshCookieName(), "");
        cookie.setPath(jwtProperties.getRefreshCookiePath());
        cookie.setHttpOnly(true);
        cookie.setSecure(jwtProperties.isRefreshCookieSecure());
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }
}
