/**
 * 定时任务层。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.2（Job 层职责：租约到期回收、冷归档、
 * 绩效落库、看板缓存刷新）、§4.2（{@code job} 目录）。
 *
 * <p>计划任务清单（实现时逐个落地）：
 * <ul>
 *   <li><b>租约回收 Job</b>：扫描 Redis ZSET（{@code lease:expiry:*}）中的到期租约，
 *       条件更新 DB 归还任务；回收次数满 3 次标记高难度（前置决策 D4）。</li>
 *   <li><b>冷归档 Job</b>：把 12 个月前的 {@code annotation_history} 分区转存对象存储
 *       （{@code kab-archive} 桶）并 DROP 分区（03 文档 §5.1）。</li>
 *   <li><b>绩效落库 Job</b>：汇总审核/质检结果写入 {@code performance} 表（DB-4）。</li>
 *   <li><b>看板刷新 Job</b>：刷新看板 Redis 计数与缓存（决策 22：无实时推送，短周期轮询）。</li>
 * </ul>
 *
 * <p>并发安全：回收类任务必须使用条件更新（DB CAS）+ Redis ZSET 条件移除，避免误回收
 * （02 文档 §2.2 Job 层约束）。
 */
package com.kab.job;
