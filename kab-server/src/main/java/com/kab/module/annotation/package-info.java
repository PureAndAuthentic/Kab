/**
 * M5 标注核心 模块。
 *
 * <p>层定位：业务模块
 * <p>主要依赖：I5、M1、I3
 * <p>负责表：annotation, annotation_history, annotation_draft
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §3.1（模块 → 分层定位）、§3.2（模块依赖关系）；
 * docs/design/04.API接口设计.md §3（接口明细）。
 *
 * <p>约定：模块内部按 controller / service / mapper / entity / dto / vo 分层；
 * 对外只暴露 service 接口，跨模块调用走接口、不直连对方 mapper（02 文档 §3.1）。
 */
package com.kab.module.annotation;
