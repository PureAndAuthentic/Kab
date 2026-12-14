package com.kab.module.template.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.template.entity.TemplateEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模板 Mapper。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates 接口
 */
@Mapper
public interface TemplateMapper extends BaseMapper<TemplateEntity> {
}