package com.kab.infra.cache;

/**
 * Redis 键命名约定。
 *
 * <p>设计依据：docs/design/04.API接口设计.md Q-API-5（{@code user:notify:last_read:{userId}}）、
 * docs/design/02.整体架构设计.md §5.1（Redis 只做互斥、到期队列、展示型计数）。
 *
 * <p>关键约束：{@code lease:*}（租约到期 ZSET）与 {@code lock:claim:*}（抢单互斥锁）
 * 属于<b>不可丢失</b>的运行时状态，因此 Redis 必须配置 {@code maxmemory-policy noeviction}
 * （deploy/conf/redis.conf），否则 LRU 淘汰会导致租约永不回收、抢单互斥失效。
 */
public final class RedisKeys {

    /** 键前缀（按子系统划分） */
    public static final String PREFIX_LEASE = "lease:";
    public static final String PREFIX_CLAIM_LOCK = "lock:claim:";
    public static final String PREFIX_AUTH = "auth:";
    public static final String PREFIX_USER = "user:";
    public static final String PREFIX_CACHE = "cache:";
    public static final String PREFIX_IDEMPOTENT = "idem:";

    private RedisKeys() {
    }

    /**
     * 租约到期 ZSET：成员为 taskId，score 为租约到期时间戳（毫秒）。
     *
     * @param taskId 任务 ID
     * @return Redis 键
     */
    public static String leaseExpiry(long taskId) {
        return PREFIX_LEASE + "expiry:" + taskId;
    }

    /**
     * 抢单互斥锁键。
     *
     * @param taskId 任务 ID
     * @return Redis 键
     */
    public static String claimLock(long taskId) {
        return PREFIX_CLAIM_LOCK + taskId;
    }

    /**
     * 已注销（吊销）的访问令牌 jti 黑名单。
     *
     * @param jti 令牌唯一标识
     * @return Redis 键
     */
    public static String revokedJti(String jti) {
        return PREFIX_AUTH + "revoked:" + jti;
    }

    /**
     * 有效的刷新令牌 jti。
     *
     * @param jti 令牌唯一标识
     * @return Redis 键
     */
    public static String refreshToken(String jti) {
        return PREFIX_AUTH + "refresh:" + jti;
    }

    /**
     * 通知已读时间戳（Q-API-5：Redis 存储，TTL 30 天）。
     *
     * @param userId 用户 ID
     * @return Redis 键
     */
    public static String notifyLastRead(long userId) {
        return PREFIX_USER + "notify:last_read:" + userId;
    }

    /**
     * 幂等键（Idempotency-Key 请求头去重，24h）。
     *
     * @param scope 业务域（如 {@code export-create}）
     * @param key   幂等键
     * @return Redis 键
     */
    public static String idempotency(String scope, String key) {
        return PREFIX_IDEMPOTENT + scope + ":" + key;
    }

    /**
     * 通用缓存键。
     *
     * @param namespace 命名空间
     * @param key       键
     * @return Redis 键
     */
    public static String cache(String namespace, String key) {
        return PREFIX_CACHE + namespace + ":" + key;
    }
}
