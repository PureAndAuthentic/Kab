package com.kab.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步执行配置。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 D（异步执行拓扑：单 app 进程，
 * MQ 消费者用独立线程池 + 独立 HikariCP 连接池）、
 * 审计日志/导出任务/归档任务等通用异步需求独立线程池。
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /** 通用异步任务线程池 Bean 名（审计日志、导出、归档等） */
    public static final String ASYNC_EXECUTOR = "kabAsyncExecutor";

    /** 消费者线程池 Bean 名 */
    public static final String CONSUMER_EXECUTOR = "consumerExecutor";

    @Bean(ASYNC_EXECUTOR)
    public ThreadPoolTaskExecutor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(256);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("kab-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Bean(CONSUMER_EXECUTOR)
    public ThreadPoolTaskExecutor consumerExecutor(AsyncConsumerProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getCorePoolSize());
        executor.setMaxPoolSize(properties.getMaxPoolSize());
        executor.setQueueCapacity(properties.getQueueCapacity());
        executor.setKeepAliveSeconds(properties.getKeepAliveSeconds());
        executor.setThreadNamePrefix(properties.getThreadNamePrefix());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
