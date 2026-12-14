/**
 * I4 统计看板的指标支撑包。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §3.1（I4 = 横切 {@code infra/metrics} +
 * 业务 {@code module/dashboard}）、§5.1（看板计数以 MySQL 为权威、Redis 做缓存）。
 *
 * <p>当前阶段（基础工程）只预留包结构；看板聚合 SQL 与缓存口径属详细设计阶段
 * （01 文档 Q4 口径待确认项）。
 */
package com.kab.infra.metrics;
