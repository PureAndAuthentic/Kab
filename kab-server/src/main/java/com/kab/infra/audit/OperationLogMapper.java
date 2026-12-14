package com.kab.infra.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作审计日志 Mapper。设计依据：docs/design/03.数据库设计.md §3.10。
 */
@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLogEntity> {
}
