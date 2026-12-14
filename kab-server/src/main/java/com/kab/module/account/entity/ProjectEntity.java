package com.kab.module.account.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import com.kab.common.enums.ProjectStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 项目实体（I2 账号成员模块 · {@code project} 表）。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.1.2（单租户 + 项目空间，决策 8）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("project")
public class ProjectEntity extends BaseEntity {

    /** 项目名称 */
    private String name;

    /** 描述 */
    private String description;

    /** 状态：ACTIVE / ARCHIVED */
    private ProjectStatus status;
}
