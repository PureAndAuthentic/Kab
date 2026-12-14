package com.kab.infra.storage;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * 对象存储健康探针。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §4.4（deploy 目录含各服务健康检查）、
 * 决策 G（RustFS 为 S3 兼容服务端）。
 */
@Component("objectStorage")
public class StorageHealthIndicator implements HealthIndicator {

    private final StorageService storageService;

    public StorageHealthIndicator(StorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public Health health() {
        try {
            boolean ready = storageService.bucketExists("kab-raw");
            return ready ? Health.up().withDetail("bucket", "kab-raw").build()
                    : Health.down().withDetail("reason", "业务桶不存在").build();
        } catch (Exception e) {
            return Health.down(e).build();
        }
    }
}
