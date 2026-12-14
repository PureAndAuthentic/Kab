package com.kab.infra.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.infra.cache.RedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Optional;

/**
 * 消息消费基类（I6 消息队列模块）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.1（事件驱动异步化）、§4.2（{@code infra/mq} 消费基类）、
 * 04 文档 §1.7（幂等消费：eventId + 业务键 24h 去重）。
 *
 * <p>子类只需实现 {@link #doConsume(String, Object)} 处理业务逻辑；
 * 基类自动处理：
 * <ul>
 *   <li>JSON 反序列化</li>
 *   <li>幂等校验（Redis SETNX，eventId + 业务键）</li>
 *   <li>异常重试与死信（失败不 ack，进入 DLQ）</li>
 *   <li>日志追踪（eventId、eventType、耗时）</li>
 * </ul>
 *
 * @param <T> 事件载荷类型
 */
public abstract class BaseConsumer<T> {

    private static final Logger log = LoggerFactory.getLogger(BaseConsumer.class);

    /** 幂等 Key 前缀 */
    protected static final String IDEMPOTENCY_PREFIX = "idempotency:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Class<T> payloadType;

    protected BaseConsumer(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, Class<T> payloadType) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.payloadType = payloadType;
    }

    /**
     * 消费入口（由 {@code @RabbitListener} 标注的具体队列方法调用）。
     *
     * @param message 原始消息
     * @param routingKey 路由键
     * @param eventType 事件类型
     */
    protected void consume(Message message, String routingKey, String eventType) {
        String eventId = Optional.ofNullable(message.getMessageProperties().getMessageId())
                .orElseGet(() -> message.getMessageProperties().getHeader(MessagingConstants.HEADER_EVENT_ID));
        String msgEventType = Optional.ofNullable(message.getMessageProperties().getHeader(MessagingConstants.HEADER_EVENT_TYPE))
                .map(Object::toString)
                .orElse(eventType);

        long start = System.currentTimeMillis();
        try {
            // 1. 反序列化
            T payload = objectMapper.readValue(message.getBody(), payloadType);

            // 2. 幂等校验：eventId + 业务键
            String businessKey = extractBusinessKey(payload);
            String idempotencyKey = IDEMPOTENCY_PREFIX + msgEventType + ":" + businessKey + ":" + eventId;
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(idempotencyKey, "1", Duration.ofHours(24));
            if (Boolean.FALSE.equals(acquired)) {
                log.info("幂等跳过 eventId={} eventType={} businessKey={}", eventId, msgEventType, businessKey);
                return; // 已处理，直接 ack
            }

            // 3. 业务处理
            doConsume(msgEventType, payload);

            log.info("消费成功 eventId={} eventType={} businessKey={} 耗时={}ms",
                    eventId, msgEventType, businessKey, System.currentTimeMillis() - start);

        } catch (Exception e) {
            log.error("消费失败 eventId={} eventType={} routingKey={}：{}",
                    eventId, msgEventType, routingKey, e.getMessage(), e);
            // 抛出异常 → Spring AMQP 不 ack → 消息进入死信队列（配置了 defaultRequeueRejected=false）
            throw new BizException(ErrorCode.INTERNAL_ERROR, "消息消费失败：" + e.getMessage(), e);
        }
    }

    /**
     * 提取业务幂等键（如 asset_id、task_id、experiment_id 等）。
     * 子类必须实现，返回唯一标识该业务实体的字符串。
     */
    protected abstract String extractBusinessKey(T payload);

    /**
     * 具体业务处理逻辑。
     * 幂等已由基类保证，此处只需实现幂等安全的业务操作。
     *
     * @param eventType 事件类型
     * @param payload   事件载荷
     */
    protected abstract void doConsume(String eventType, T payload);
}