package com.kab.module.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.account.entity.ProjectEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目 Mapper。设计依据：docs/design/03.数据库设计.md §3.1.2。
 */
@Mapper
public interface ProjectMapper extends BaseMapper<ProjectEntity> {
}
