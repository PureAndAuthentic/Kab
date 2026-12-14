package com.kab.module.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.account.entity.ProjectMemberEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目成员 Mapper。设计依据：docs/design/03.数据库设计.md §3.1.3。
 */
@Mapper
public interface ProjectMemberMapper extends BaseMapper<ProjectMemberEntity> {
}
