package com.kab.module.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.account.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper。
 *
 * <p>设计依据：docs/design/03.数据库设计.md §3.1.1；持久层统一使用 MyBatis-Plus（决策 B）。
 */
@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {
}
