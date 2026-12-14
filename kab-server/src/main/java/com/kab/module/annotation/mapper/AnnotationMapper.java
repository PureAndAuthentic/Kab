package com.kab.module.annotation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.annotation.entity.AnnotationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 标注结果 Mapper。
 */
@Mapper
public interface AnnotationMapper extends BaseMapper<AnnotationEntity> {
}