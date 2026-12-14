package com.kab.infra.mq;

/**
 * 消息队列常量（I6 消息队列横切能力）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.1（重耗时链路通过 RabbitMQ 事件驱动异步化）、
 * §2.2（异步消费层）、§4.2（{@code infra/mq} 目录：声明/发布/消费基类、幂等）。
 *
 * <p>说明：交换机与死信结构在此锁定；<b>各业务队列与路由键</b>属于 MQ 事件契约，
 * 按 04 文档 §「范围」约定在详细设计阶段补充，故此处只提供基座，不预置业务队列。
 */
public final class MessagingConstants {

    /** 业务事件交换机（topic 类型） */
    public static final String EVENT_EXCHANGE = "kab.event";

    /** 死信交换机 */
    public static final String DEAD_LETTER_EXCHANGE = "kab.event.dlx";

    /** 死信队列 */
    public static final String DEAD_LETTER_QUEUE = "kab.event.dlq";

    /** 死信路由键 */
    public static final String DEAD_LETTER_ROUTING_KEY = "kab.event.dead";

    /** 消息头：事件唯一标识 */
    public static final String HEADER_EVENT_ID = "x-event-id";

    /** 消息头：事件类型 */
    public static final String HEADER_EVENT_TYPE = "x-event-type";

    private MessagingConstants() {
    }
}
