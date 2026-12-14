package com.kab.infra.security.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户所属项目选项（登录响应与 /auth/me 中的项目列表）。
 *
 * @param id   项目 ID
 * @param name 项目名称
 * @param role 项目内角色
 */
@Schema(description = "项目选项")
public record ProjectOptionVO(Long id, String name, String role) {
}
