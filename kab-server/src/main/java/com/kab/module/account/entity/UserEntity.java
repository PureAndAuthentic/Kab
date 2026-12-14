package com.kab.module.account.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import com.kab.common.enums.UserStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 用户实体（I2 账号成员模块 · {@code user} 表）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.1.1。
 *
 * <p>注意：{@code user} 表<b>没有</b>全局角色字段——项目创建入口由种子管理员判定
 * （04 文档 Q-API-4）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user")
public class UserEntity extends BaseEntity {

    /** 登录名 */
    private String username;

    /** 邮箱 */
    private String email;

    /** BCrypt 密码哈希（不对外暴露） */
    private String passwordHash;

    /** 显示名 */
    private String displayName;

    /** 头像 URL */
    private String avatarUrl;

    /** 状态：ACTIVE / DISABLED */
    private UserStatus status;

    /** 最后登录时间（UTC） */
    private LocalDateTime lastLoginAt;
}
