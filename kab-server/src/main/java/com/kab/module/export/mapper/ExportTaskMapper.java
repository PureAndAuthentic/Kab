package com.kab.module.export.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.export.entity.ExportTaskEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 导出任务 Mapper。
 */
@Mapper
public interface ExportTaskMapper extends BaseMapper<ExportTaskEntity> {
}