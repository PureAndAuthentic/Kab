package com.kab.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * MyBatis-Plus 配置：审计字段自动填充。
 *
 * <p>设计依据：docs/rules/database-rules.md §2（时间字段命名）、§3（时间统一 UTC 存储）、
 * CLAUDE.md §3（审计字段 {@code created_at / updated_at / created_by / updated_by}）、
 * docs/design/02.整体架构设计.md §1.2 决策 F。
 *
 * <p>说明：<b>不注册分页插件</b>——决策 5/13 明确禁止 {@code LIMIT offset} 分页，
 * 列表一律走游标分页（{@code common/util/CursorCodec}）。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new AuditMetaObjectHandler();
    }

    /**
     * 审计字段填充器。
     *
     * <p>时间统一按 UTC 写入（DB 为 DATETIME + UTC 存储），与 MySQL {@code default-time-zone=UTC} 一致。
     */
    public static class AuditMetaObjectHandler implements MetaObjectHandler {

        @Override
        public void insertFill(MetaObject metaObject) {
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
            strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
            strictInsertFill(metaObject, "createdBy", Long.class, currentUserId());
            strictInsertFill(metaObject, "updatedBy", Long.class, currentUserId());
        }

        @Override
        public void updateFill(MetaObject metaObject) {
            strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now(ZoneOffset.UTC));
            strictUpdateFill(metaObject, "updatedBy", Long.class, currentUserId());
        }

        /** 当前操作人；未登录（系统任务）时为空。 */
        private Long currentUserId() {
            try {
                return com.kab.common.context.ProjectContextHolder.get() == null
                        ? null
                        : com.kab.common.context.ProjectContextHolder.get().userId();
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
