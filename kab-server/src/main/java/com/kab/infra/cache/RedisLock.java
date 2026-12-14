package com.kab.infra.cache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

/**
 * Redis 分布式互斥锁。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §5.1（抢单 = Redis 锁 + DB 条件更新双重保障）、
 * §5.3（Redis 只做互斥、到期队列、展示型计数）。
 *
 * <p>实现要点：{@code SET key value NX PX ttl} 加锁；解锁用 Lua 脚本比对持有者后再删除，
 * 避免误删他人持有的锁。
 */
@Component
public class RedisLock {

    /** 释放锁的 Lua 脚本：值匹配才删除 */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisLock(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 尝试加锁。
     *
     * @param key 锁键
     * @param ttl 锁自动释放时间
     * @return 加锁成功返回持有者标识，否则返回 null
     */
    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        return Boolean.TRUE.equals(ok) ? token : null;
    }

    /**
     * 释放锁（仅持有者可释放）。
     *
     * @param key   锁键
     * @param token 持有者标识
     */
    public void unlock(String key, String token) {
        if (token == null) {
            return;
        }
        redisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(key), token);
    }

    /**
     * 加锁并执行操作，结束后自动释放。
     *
     * @param key     锁键
     * @param ttl     锁自动释放时间
     * @param action  锁内执行的动作
     * @param <T>     返回类型
     * @return 动作返回值；未抢到锁时返回 null
     */
    public <T> T withLock(String key, Duration ttl, java.util.function.Supplier<T> action) {
        String token = tryLock(key, ttl);
        if (token == null) {
            return null;
        }
        try {
            return action.get();
        } finally {
            unlock(key, token);
        }
    }
}
