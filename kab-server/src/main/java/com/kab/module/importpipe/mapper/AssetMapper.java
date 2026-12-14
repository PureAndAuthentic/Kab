package com.kab.module.importpipe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.importpipe.entity.AssetEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 资产 Mapper。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 assets 接口
 */
@Mapper
public interface AssetMapper extends BaseMapper<AssetEntity> {
}