package com.kab.module.template.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.template.entity.TemplateVersionEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模板版本 Mapper。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions 接口
 */
@Mapper
public interface TemplateVersionMapper extends BaseMapper<TemplateVersionEntity> {
}