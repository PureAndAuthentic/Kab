package com.kab.module.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.task.entity.TaskEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 任务 Mapper。
 */
@Mapper
public interface TaskMapper extends BaseMapper<TaskEntity> {
}