package com.kab.infra.security.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 当前用户信息。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1 登录响应中的 {@code user} 结构。
 *
 * @param id          用户 ID
 * @param username    登录名
 * @param displayName 显示名
 * @param email       邮箱
 * @param projects    所属项目列表（含角色）
 */
@Schema(description = "当前用户信息")
public record UserInfoVO(Long id, String username, String displayName, String email,
                         List<ProjectOptionVO> projects) {
}
