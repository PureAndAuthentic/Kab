package com.kab.module.dataset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.dataset.entity.FrameMapEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 时间轴映射 Mapper（只读，导入管道内部写入）。
 */
@Mapper
public interface FrameMapMapper extends BaseMapper<FrameMapEntity> {
}