package com.kab.infra.security.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录请求。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1（username 1-64、password 8-64；
 * 失败返回 401/20001 BAD_CREDENTIALS）。
 */
@Schema(description = "登录请求")
public class LoginRequest {

    @Schema(description = "登录名", example = "admin", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "用户名不能为空")
    @Size(min = 1, max = 64, message = "用户名长度必须在 1-64 之间")
    private String username;

    @Schema(description = "密码", example = "Kab@2026", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码长度必须在 8-64 之间")
    private String password;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
