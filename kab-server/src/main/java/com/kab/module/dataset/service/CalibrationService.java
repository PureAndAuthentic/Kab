package com.kab.module.dataset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.dataset.dto.CalibrationDTO;
import com.kab.module.dataset.entity.CalibrationEntity;
import com.kab.module.dataset.entity.DatasetEntity;
import com.kab.module.dataset.mapper.CalibrationMapper;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.dataset.vo.CalibrationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 标定服务（版本化）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 calibrations 接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CalibrationService {

    private final CalibrationMapper calibrationMapper;
    private final DatasetMapper datasetMapper;

    /**
     * 标定版本列表。
     */
    public IPage<CalibrationVO> list(Long datasetId, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<CalibrationEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<CalibrationEntity> result = calibrationMapper.selectPage(page, Wrappers.<CalibrationEntity>lambdaQuery()
                .eq(CalibrationEntity::getDatasetId, datasetId)
                .orderByDesc(CalibrationEntity::getId));

        return result.convert(this::toVO);
    }

    /**
     * 新建标定版本（矩阵结构校验）。
     */
    @Transactional
    public CalibrationVO create(Long datasetId, CalibrationDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验版本号唯一性
        boolean exists = calibrationMapper.exists(Wrappers.<CalibrationEntity>lambdaQuery()
                .eq(CalibrationEntity::getDatasetId, datasetId)
                .eq(CalibrationEntity::getVersionNo, dto.getVersionNo()));
        if (exists) {
            throw new BizException(ErrorCode.DUPLICATE_KEY, "标定版本号已存在");
        }

        // 校验外参矩阵格式（4x4 JSON 数组）
        if (!isValidExtrinsicMatrix(dto.getExtrinsicMatrix())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "外参矩阵格式错误：必须为 4x4 数组");
        }

        CalibrationEntity entity = new CalibrationEntity();
        entity.setDatasetId(datasetId);
        entity.setProjectId(projectId);
        entity.setVersionNo(dto.getVersionNo());
        entity.setSourceEpisodeId(dto.getSourceEpisodeId());
        entity.setExtrinsicMatrix(dto.getExtrinsicMatrix());
        entity.setTimeOffsetSec(dto.getTimeOffsetSec());
        entity.setTargetFrame(dto.getTargetFrame());
        entity.setStatus("VALID");

        calibrationMapper.insert(entity);
        return toVO(entity);
    }

    /**
     * 弃用标定版本（被 PENDING 导入任务引用不可弃用）。
     */
    @Transactional
    public void deprecate(Long calibrationId) {
        Long projectId = ProjectContextHolder.require().projectId();
        CalibrationEntity entity = calibrationMapper.selectOne(Wrappers.<CalibrationEntity>lambdaQuery()
                .eq(CalibrationEntity::getId, calibrationId)
                .eq(CalibrationEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // TODO: 检查是否被 PENDING 导入任务引用
        // 暂时跳过

        entity.setStatus("DEPRECATED");
        calibrationMapper.updateById(entity);
    }

    private CalibrationVO toVO(CalibrationEntity entity) {
        CalibrationVO vo = new CalibrationVO();
        vo.setId(entity.getId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setProjectId(entity.getProjectId());
        vo.setVersionNo(entity.getVersionNo());
        vo.setSourceEpisodeId(entity.getSourceEpisodeId());
        vo.setExtrinsicMatrix(entity.getExtrinsicMatrix());
        vo.setTimeOffsetSec(entity.getTimeOffsetSec());
        vo.setTargetFrame(entity.getTargetFrame());
        vo.setStatus(entity.getStatus());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    /**
     * 简单的 4x4 矩阵格式校验。
     */
    private boolean isValidExtrinsicMatrix(String matrixJson) {
        if (matrixJson == null || matrixJson.isBlank()) {
            return false;
        }
        try {
            com.fasterxml.jackson.databind.JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(matrixJson);
            if (!node.isArray() || node.size() != 4) {
                return false;
            }
            for (com.fasterxml.jackson.databind.JsonNode row : node) {
                if (!row.isArray() || row.size() != 4) {
                    return false;
                }
                for (com.fasterxml.jackson.databind.JsonNode val : row) {
                    if (!val.isNumber()) {
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}