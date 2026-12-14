package com.kab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 异步消费线程池配置。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 D（MQ 消费者用独立线程池 +
 * 独立 HikariCP 连接池）、需求非功能（异步管道独立线程/连接池）。
 */
@ConfigurationProperties(prefix = "kab.async.consumer")
public class AsyncConsumerProperties {

    /** 核心线程数 */
    private int corePoolSize = 4;

    /** 最大线程数 */
    private int maxPoolSize = 8;

    /** 队列容量 */
    private int queueCapacity = 256;

    /** 空闲线程存活秒数 */
    private int keepAliveSeconds = 60;

    /** 消费者线程名前缀 */
    private String threadNamePrefix = "kab-consumer-";

    public int getCorePoolSize() {
        return corePoolSize;
    }

    public void setCorePoolSize(int corePoolSize) {
        this.corePoolSize = corePoolSize;
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    public void setMaxPoolSize(int maxPoolSize) {
        this.maxPoolSize = maxPoolSize;
    }

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }

    public int getKeepAliveSeconds() {
        return keepAliveSeconds;
    }

    public void setKeepAliveSeconds(int keepAliveSeconds) {
        this.keepAliveSeconds = keepAliveSeconds;
    }

    public String getThreadNamePrefix() {
        return threadNamePrefix;
    }

    public void setThreadNamePrefix(String threadNamePrefix) {
        this.threadNamePrefix = threadNamePrefix;
    }
}
