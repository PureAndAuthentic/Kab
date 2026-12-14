package com.kab.infra.audit;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作审计日志实体（I3 审计日志模块 · {@code operation_log} 表）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.10。
 *
 * <p>注意：该表<b>没有</b> {@code updated_at / created_by / updated_by}，
 * 因此不继承 {@code common/entity/BaseEntity}，只保留 {@code created_at}。
 */
@Data
@TableName("operation_log")
public class OperationLogEntity {

    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 项目 ID */
    private Long projectId;

    /** 操作人用户 ID */
    private Long userId;

    /** 动作 */
    private String action;

    /** 资源类型 */
    private String resourceType;

    /** 资源 ID（可空） */
    private Long resourceId;

    /** 明细 JSON（可空） */
    private String detailJson;

    /** 来源 IP */
    private String ipAddress;

    /** 发生时间（UTC，自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
