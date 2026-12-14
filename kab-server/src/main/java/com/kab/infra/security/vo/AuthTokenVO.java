package com.kab.infra.security.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 认证结果。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1（登录响应 data 结构）。
 *
 * <p>安全约定：刷新令牌默认只通过 HttpOnly Cookie 下发（02 文档决策 D1），
 * {@code refreshToken} 字段仅在显式开启 {@code kab.jwt.expose-refresh-token-in-body} 时才返回。
 *
 * @param accessToken  访问令牌（前端仅存内存）
 * @param refreshToken 刷新令牌（默认不返回，见类注释）
 * @param user         当前用户信息
 */
@Schema(description = "认证结果")
public record AuthTokenVO(String accessToken, String refreshToken, UserInfoVO user) {
}
