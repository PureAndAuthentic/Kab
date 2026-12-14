package com.kab.infra.mq;

import com.kab.infra.cache.RedisKeys;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 消费幂等支持。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.2（Consumer 以 asset_id / task_id 幂等）、
 * docs/design/04.API接口设计.md §1.7（幂等重放返回首次结果，code 10008）。
 */
@Component
public class IdempotencySupport {

    private final StringRedisTemplate redisTemplate;

    public IdempotencySupport(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试登记一次处理。
     *
     * @param scope 业务域（如 {@code import-parse}）
     * @param key   业务幂等键（如 asset_id）
     * @param ttl   登记有效期
     * @return true 表示首次处理；false 表示重复消息，应跳过
     */
    public boolean claim(String scope, String key, Duration ttl) {
        try {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(RedisKeys.idempotency(scope, key), "1", ttl);
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            // Redis 不可用时不阻断业务（由 DB 唯一约束与状态机兜底）
            return true;
        }
    }

    /**
     * 释放幂等登记（处理失败时允许重投）。
     *
     * @param scope 业务域
     * @param key   业务幂等键
     */
    public void release(String scope, String key) {
        try {
            redisTemplate.delete(RedisKeys.idempotency(scope, key));
        } catch (Exception ignored) {
            // 忽略：失败时由 TTL 自然过期
        }
    }
}
