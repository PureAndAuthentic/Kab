/**
 * M3 导入管道 · 异步消费层。
 *
 * <p>层职责见 docs/design/02.整体架构设计.md §2.2：消费 RabbitMQ 事件执行重耗时管道，
 * 使用独立线程池与独立连接池，以 asset_id / task_id 幂等（§4.2：infra/mq 幂等基类）。
 */
package com.kab.module.importpipe.consumer;
