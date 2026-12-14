package com.kab.module.dataset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.dataset.entity.CalibrationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 标定 Mapper。
 */
@Mapper
public interface CalibrationMapper extends BaseMapper<CalibrationEntity> {
}