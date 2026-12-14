package com.kab.module.dataset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.dataset.entity.DatasetEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 数据集 Mapper。
 */
@Mapper
public interface DatasetMapper extends BaseMapper<DatasetEntity> {
}