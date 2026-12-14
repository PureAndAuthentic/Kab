package com.kab.module.account.vo;

import com.kab.common.enums.ProjectRole;

import java.util.Set;

/**
 * 项目视图对象。
 */
public record ProjectVO(
        Long id,
        String name,
        String description,
        String status,
        Set<ProjectRole> roles
) {
}