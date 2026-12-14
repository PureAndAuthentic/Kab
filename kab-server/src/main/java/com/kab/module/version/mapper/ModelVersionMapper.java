package com.kab.module.version.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.version.entity.ModelVersionEntity;
import org.apache.ibatis.annotations.Param;

/**
 * 模型版本 Mapper。
 */
public interface ModelVersionMapper extends BaseMapper<ModelVersionEntity> {

    /**
     * 根据项目 ID 和版本号查询版本。
     */
    ModelVersionEntity selectByProjectAndVersionNo(@Param("projectId") Long projectId, @Param("versionNo") String versionNo);
}