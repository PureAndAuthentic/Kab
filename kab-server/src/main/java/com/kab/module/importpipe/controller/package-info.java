/**
 * M3 导入管道 · controller 层。
 *
 * <p>层职责见 docs/design/02.整体架构设计.md §2.2：
 * Controller 负责 REST 路由、Result<T>、参数校验与 OpenAPI 注解；
 * Service 是唯一事务持有者，负责业务编排与状态机；
 * Mapper 只做游标分页与聚合 SQL，禁止 LIMIT offset；
 * entity 对应 DB 表（无物理外键），dto 为入参，vo 为出参。
 */
package com.kab.module.importpipe.controller;
