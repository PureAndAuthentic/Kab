package com.kab.config;

import com.kab.common.context.DataSourceRoute;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 数据源配置：Web 请求池 + 异步管道池（双 HikariCP），按线程路由。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 D（MQ 消费者用独立线程池 +
 * 独立 HikariCP 连接池）、§5.3（单机内存争抢风险 → 独立池 + 限并发）。
 *
 * <p>实现方式：对外暴露一个路由数据源（primary），Web 线程走默认池，
 * 异步消费线程通过 {@link DataSourceRoute#useAsync()} 切到异步池，
 * 从而在保持单一 SqlSessionFactory / Mapper 的前提下实现连接池隔离。
 */
@Configuration
@EnableConfigurationProperties({AsyncDataSourceProperties.class})
public class DataSourceConfig {

    /** Web 请求线程池 Bean 名 */
    public static final String WEB_POOL = "webDataSource";

    /** 异步管道线程池 Bean 名 */
    public static final String ASYNC_POOL = "asyncDataSource";

    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource webDataSource(DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean
    public HikariDataSource asyncDataSource(AsyncDataSourceProperties properties) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(properties.getUrl());
        dataSource.setUsername(properties.getUsername());
        dataSource.setPassword(properties.getPassword());
        dataSource.setPoolName(properties.getPoolName());
        dataSource.setMaximumPoolSize(properties.getMaximumPoolSize());
        dataSource.setMinimumIdle(properties.getMinimumIdle());
        dataSource.setConnectionTimeout(properties.getConnectionTimeout());
        dataSource.setMaxLifetime(properties.getMaxLifetime());
        dataSource.setAutoCommit(true);
        return dataSource;
    }

    @Bean
    @Primary
    public DataSource routingDataSource(@Qualifier(WEB_POOL) DataSource webDataSource,
                                        @Qualifier(ASYNC_POOL) DataSource asyncDataSource) {
        Map<Object, Object> targets = new LinkedHashMap<>();
        targets.put(DataSourceRoute.WEB, webDataSource);
        targets.put(DataSourceRoute.ASYNC, asyncDataSource);
        AbstractRoutingDataSource routing = new AbstractRoutingDataSource() {
            @Override
            protected Object determineCurrentLookupKey() {
                return DataSourceRoute.current();
            }
        };
        routing.setTargetDataSources(targets);
        routing.setDefaultTargetDataSource(webDataSource);
        routing.afterPropertiesSet();
        return routing;
    }
}
