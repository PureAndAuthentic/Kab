package com.kab.module.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kab.module.review.entity.ReviewRecordEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审核记录 Mapper。
 */
@Mapper
public interface ReviewRecordMapper extends BaseMapper<ReviewRecordEntity> {
}