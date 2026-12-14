package com.kab.module.account.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import com.kab.common.enums.MemberStatus;
import com.kab.common.enums.ProjectRole;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 项目成员实体（I2 账号成员模块 · {@code project_member} 表）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.1.3、04 文档 §2.2（项目内角色）。
 *
 * <p>无物理外键（database-rules §4.2）：{@code projectId} / {@code userId} 为逻辑关联字段。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("project_member")
public class ProjectMemberEntity extends BaseEntity {

    /** 所属项目 ID */
    private Long projectId;

    /** 用户 ID */
    private Long userId;

    /** 项目内角色 */
    private ProjectRole role;

    /** 成员状态：ACTIVE / DISABLED */
    private MemberStatus status;
}
