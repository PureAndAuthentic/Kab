package com.kab.module.version.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.version.entity.DatasetVersionEntity;
import org.apache.ibatis.annotations.Param;

/**
 * 数据集版本 Mapper。
 */
public interface DatasetVersionMapper extends BaseMapper<DatasetVersionEntity> {

    /**
     * 根据项目 ID 和版本号查询版本。
     */
    DatasetVersionEntity selectByProjectAndVersionNo(@Param("projectId") Long projectId, @Param("versionNo") String versionNo);
}