package com.kab.common.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 实体基类：自增主键 + 审计字段。
 *
 * <p>设计依据：docs/rules/database-rules.md §4.1（统一自增主键）、§2（snake_case 命名）、
 * CLAUDE.md §3（审计字段 {@code created_at / updated_at / created_by / updated_by}）、
 * docs/design/02.整体架构设计.md §1.2 决策 F。
 *
 * <p>审计字段由 {@code config/MybatisPlusConfig} 的 MetaObjectHandler 自动填充，
 * 业务代码不需要手工赋值。
 */
@Getter
@Setter
public abstract class BaseEntity {

    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 创建时间（UTC） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间（UTC） */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 创建人（用户 ID；系统任务为空） */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人（用户 ID；系统任务为空） */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
