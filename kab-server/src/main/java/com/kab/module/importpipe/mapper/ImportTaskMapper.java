package com.kab.module.importpipe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.importpipe.entity.ImportTaskEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 导入任务 Mapper。
 */
@Mapper
public interface ImportTaskMapper extends BaseMapper<ImportTaskEntity> {
}