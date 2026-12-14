package com.kab.module.template.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.template.entity.CategoryEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 标签 Mapper。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 categories 接口
 */
@Mapper
public interface CategoryMapper extends BaseMapper<CategoryEntity> {
}