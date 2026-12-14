package com.kab.module.dataset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.dataset.entity.SplitEpisodeEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 切分-Episode 关联 Mapper。
 */
@Mapper
public interface SplitEpisodeMapper extends BaseMapper<SplitEpisodeEntity> {
}