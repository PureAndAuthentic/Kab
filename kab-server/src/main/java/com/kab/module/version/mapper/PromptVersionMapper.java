package com.kab.module.version.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.version.entity.PromptVersionEntity;
import org.apache.ibatis.annotations.Param;

/**
 * 提示词版本 Mapper。
 */
public interface PromptVersionMapper extends BaseMapper<PromptVersionEntity> {

    /**
     * 根据项目 ID 和版本号查询版本。
     */
    PromptVersionEntity selectByProjectAndVersionNo(@Param("projectId") Long projectId, @Param("versionNo") String versionNo);
}