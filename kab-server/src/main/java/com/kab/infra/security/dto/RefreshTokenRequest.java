package com.kab.infra.security.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 刷新令牌请求。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1（body: refreshToken）。
 *
 * <p>安全说明：浏览器端优先使用服务端下发的 HttpOnly Cookie（02 文档决策 D1），
 * 此处保留 body 字段用于非浏览器客户端；两种来源都接受。
 */
@Schema(description = "刷新令牌请求")
public class RefreshTokenRequest {

    @Schema(description = "刷新令牌（浏览器端可留空，改用 HttpOnly Cookie）")
    @Size(max = 4096, message = "刷新令牌过长")
    private String refreshToken;

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
