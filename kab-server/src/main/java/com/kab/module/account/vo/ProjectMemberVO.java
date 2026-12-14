package com.kab.module.account.vo;

/**
 * 项目成员视图对象。
 */
public record ProjectMemberVO(
        Long id,
        Long projectId,
        Long userId,
        String role,
        String status
) {
}