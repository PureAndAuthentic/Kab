package com.kab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 异步管道专用数据源配置（独立 HikariCP 连接池）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 D（异步管道独立线程 + 独立连接池）、
 * §5.3 风险缓解（单机内存争抢，需流式 + 独立池 + 限并发）。
 */
@ConfigurationProperties(prefix = "kab.datasource.async")
public class AsyncDataSourceProperties {

    /** JDBC 连接串 */
    private String url = "jdbc:mysql://localhost:3307/kab?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true";

    /** 用户名 */
    private String username = "root";

    /** 密码 */
    private String password = "kab_root_password";

    /** 连接池名（监控指标区分用） */
    private String poolName = "kab-async-pool";

    /** 最大连接数（异步管道专用，控制在总连接预算内） */
    private int maximumPoolSize = 10;

    /** 最小空闲连接数 */
    private int minimumIdle = 2;

    /** 连接获取超时（毫秒） */
    private long connectionTimeout = 30000;

    /** 连接最大存活时间（毫秒） */
    private long maxLifetime = 900000;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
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

    public String getPoolName() {
        return poolName;
    }

    public void setPoolName(String poolName) {
        this.poolName = poolName;
    }

    public int getMaximumPoolSize() {
        return maximumPoolSize;
    }

    public void setMaximumPoolSize(int maximumPoolSize) {
        this.maximumPoolSize = maximumPoolSize;
    }

    public int getMinimumIdle() {
        return minimumIdle;
    }

    public void setMinimumIdle(int minimumIdle) {
        this.minimumIdle = minimumIdle;
    }

    public long getConnectionTimeout() {
        return connectionTimeout;
    }

    public void setConnectionTimeout(long connectionTimeout) {
        this.connectionTimeout = connectionTimeout;
    }

    public long getMaxLifetime() {
        return maxLifetime;
    }

    public void setMaxLifetime(long maxLifetime) {
        this.maxLifetime = maxLifetime;
    }
}
