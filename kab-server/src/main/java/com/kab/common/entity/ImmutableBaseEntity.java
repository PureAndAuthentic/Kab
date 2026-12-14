package com.kab.common.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 不可变实体基类：自增主键 + 仅创建时间审计字段（无创建人、无更新字段）。
 *
 * <p>适用于只写不改、无需追踪创建人的表（如血缘关系等）。
 *
 * <p>设计依据：docs/rules/database-rules.md §4.1（统一自增主键）、§2（snake_case 命名）、
 * CLAUDE.md §3（审计字段 {@code created_at}）。
 *
 * <p>审计字段由 {@code config/MybatisPlusConfig} 的 MetaObjectHandler 自动填充，
 * 业务代码不需要手工赋值。
 */
@Getter
@Setter
public abstract class ImmutableBaseEntity {

    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 创建时间（UTC） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
