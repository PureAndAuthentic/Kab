package com.kab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 种子管理员配置。
 *
 * <p>设计依据：docs/design/04.API接口设计.md Q-API-4（已确认种子管理员账号：部署时通过 env
 * 配置超级管理员，代码层判定全局 {@code project:create} 权限，user 表不增加全局角色字段）。
 */
@ConfigurationProperties(prefix = "kab.seed-admin")
public class SeedAdminProperties {

    /** 是否启用种子管理员初始化 */
    private boolean enabled = true;

    /** 登录名 */
    private String username = "admin";

    /** 初始密码（仅首次初始化使用，生产必须覆盖） */
    private String password = "Kab@2026";

    /** 显示名 */
    private String displayName = "系统管理员";

    /** 邮箱 */
    private String email = "admin@kab.local";

    /** 初始化时同步创建并授予 OWNER 角色的项目名；为空表示不创建项目 */
    private String projectName = "默认项目";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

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

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }
}
