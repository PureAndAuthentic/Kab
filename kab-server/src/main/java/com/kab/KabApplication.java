package com.kab;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

/**
 * Kab 具身智能数据标注平台 · 后端启动类（模块化单体）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.1（模块化单体 + 事件驱动异步）、
 * §4.2（单 Maven 模块 + package-by-feature）、决策 C（JDK 17 + Spring Boot 3.3.x）。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@MapperScan({"com.kab.module.**.mapper", "com.kab.infra.audit"})
public class KabApplication {

    public static void main(String[] args) {
        // 统一 UTC：DB 为 DATETIME + UTC 存储（database-rules §3.5），避免宿主机时区影响写入与读取
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(KabApplication.class, args);
    }
}
