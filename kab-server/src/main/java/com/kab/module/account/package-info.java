/**
 * I2 账号成员模块。
 *
 * <p>层定位：业务（基础模块）
 * <p>主要依赖：I1
 * <p>负责表：user, project, project_member
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §3.1、docs/design/03.数据库设计.md §3.1。
 *
 * <p>说明：{@code user} 表无全局角色字段，项目创建入口由种子管理员判定
 * （04 文档 Q-API-4）；当前阶段仅落地认证所需的实体与 Mapper，
 * 用户/项目/成员的 CRUD 接口属 I2 业务实现阶段。
 */
package com.kab.module.account;
