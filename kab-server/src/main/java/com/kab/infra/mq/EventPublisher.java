package com.kab.infra.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * 事件发布器（I6 消息队列横切能力）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.1（重耗时链路事件驱动异步化）、
 * §2.2（Service 发布事件 → MQ → Consumer）。
 *
 * <p>约定：每条消息携带 {@code eventId}（UUID），消费端据此做幂等（以 asset_id / task_id 为业务键）。
 * 路由键与队列按业务模块在实现时声明（事件契约属详细设计阶段）。
 */
@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    /** 消息头：事件 ID */
    public static final String HEADER_EVENT_ID = "eventId";

    /** 消息头：事件类型 */
    public static final String HEADER_EVENT_TYPE = "eventType";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public EventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 发布事件。
     *
     * @param routingKey 路由键（如 {@code import.submitted}）
     * @param eventType  事件类型（用于消费端分流）
     * @param payload    事件载荷
     * @return 事件 ID
     */
    public String publish(String routingKey, String eventType, Object payload) {
        String eventId = UUID.randomUUID().toString();
        try {
            byte[] body = objectMapper.writeValueAsBytes(payload);
            rabbitTemplate.convertAndSend(MessagingConstants.EVENT_EXCHANGE, routingKey, body, message -> {
                message.getMessageProperties().setMessageId(eventId);
                message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                message.getMessageProperties().setHeader(HEADER_EVENT_ID, eventId);
                message.getMessageProperties().setHeader(HEADER_EVENT_TYPE, eventType);
                return message;
            });
            log.info("已发布事件 type={} routingKey={} eventId={}", eventType, routingKey, eventId);
            return eventId;
        } catch (Exception e) {
            log.error("发布事件失败 type={} routingKey={}：{}", eventType, routingKey, e.getMessage(), e);
            throw new IllegalStateException("事件发布失败", e);
        }
    }

    /** 幂等登记有效期（04 文档 §1.7：Idempotency-Key 24h 去重）。 */
    public static Duration idempotencyTtl() {
        return Duration.ofHours(24);
    }
}
