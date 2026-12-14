package com.kab.infra.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 热点缓存读取封装（防击穿 + 防穿透）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §5.1（缓存热点模板/标签、看板计数、池计数；
 * 防击穿(互斥重建) + 防穿透(空值)）、决策 11/13/22。
 *
 * <p>策略：
 * <ul>
 *   <li>命中缓存直接返回；</li>
 *   <li>未命中时用互斥锁保证同一时刻只有一个线程回源重建（防击穿）；</li>
 *   <li>回源结果为 null 时写入空值占位并设置较短 TTL（防穿透）；</li>
 *   <li>Redis 异常时降级为直接回源，保证可用性。</li>
 * </ul>
 */
@Component
public class CacheClient {

    private static final Logger log = LoggerFactory.getLogger(CacheClient.class);

    /** 空值占位符（防止对不存在的 key 反复回源） */
    private static final String NULL_SENTINEL = "__NULL__";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final RedisLock redisLock;

    public CacheClient(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, RedisLock redisLock) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.redisLock = redisLock;
    }

    /**
     * 读取缓存，未命中则回源并写入缓存。
     *
     * @param namespace 命名空间（如 {@code template}）
     * @param key       键
     * @param ttl       缓存有效期
     * @param type      值类型
     * @param loader    回源逻辑
     * @param <T>       值类型
     * @return 值；回源结果为 null 时返回 null
     */
    public <T> T getOrLoad(String namespace, String key, Duration ttl, Class<T> type, Supplier<T> loader) {
        String redisKey = RedisKeys.cache(namespace, key);
        try {
            String cached = redisTemplate.opsForValue().get(redisKey);
            if (cached != null) {
                if (NULL_SENTINEL.equals(cached)) {
                    return null;
                }
                return objectMapper.readValue(cached, type);
            }
        } catch (Exception e) {
            log.warn("读取缓存失败 [{}]，降级直接回源：{}", redisKey, e.getMessage());
            return loader.get();
        }

        // 防击穿：互斥重建
        String lockKey = redisKey + ":lock";
        String token = redisLock.tryLock(lockKey, Duration.ofSeconds(10));
        if (token == null) {
            // 其它线程正在重建，稍候重试读缓存
            try {
                Thread.sleep(50);
                String cached = redisTemplate.opsForValue().get(redisKey);
                if (cached != null) {
                    return NULL_SENTINEL.equals(cached) ? null : objectMapper.readValue(cached, type);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("等待缓存重建失败 [{}]：{}", redisKey, e.getMessage());
            }
            return loader.get();
        }
        try {
            T value = loader.get();
            try {
                String payload = value == null ? NULL_SENTINEL : objectMapper.writeValueAsString(value);
                // 空值占位使用较短 TTL
                redisTemplate.opsForValue().set(redisKey, payload, value == null ? Duration.ofSeconds(60) : ttl);
            } catch (Exception e) {
                log.warn("写入缓存失败 [{}]：{}", redisKey, e.getMessage());
            }
            return value;
        } finally {
            redisLock.unlock(lockKey, token);
        }
    }

    /**
     * 主动失效缓存。
     *
     * @param namespace 命名空间
     * @param key       键
     */
    public void evict(String namespace, String key) {
        try {
            redisTemplate.delete(RedisKeys.cache(namespace, key));
        } catch (Exception e) {
            log.warn("失效缓存失败：{}", e.getMessage());
        }
    }
}
