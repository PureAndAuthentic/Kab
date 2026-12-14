package com.kab.module.dataset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.dataset.dto.DatasetDTO;
import com.kab.module.dataset.entity.DatasetEntity;
import com.kab.module.dataset.entity.EpisodeEntity;
import com.kab.module.dataset.entity.SceneGroupEntity;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.dataset.mapper.EpisodeMapper;
import com.kab.module.dataset.mapper.SceneGroupMapper;
import com.kab.module.template.entity.TemplateVersionEntity;
import com.kab.module.template.mapper.TemplateVersionMapper;
import com.kab.module.dataset.vo.DatasetVO;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.SceneGroupVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据集服务。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets 接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatasetService {

    private final DatasetMapper datasetMapper;
    private final EpisodeMapper episodeMapper;
    private final SceneGroupMapper sceneGroupMapper;
    private final TemplateVersionMapper templateVersionMapper;

    /**
     * 数据集列表（游标分页，含统计卡数据）。
     */
    public IPage<DatasetVO> list(String status, String keyword, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        Page<DatasetEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<DatasetEntity> result = datasetMapper.selectPage(page, Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getProjectId, projectId)
                .eq(status != null && !status.isBlank(), DatasetEntity::getStatus, status)
                .like(keyword != null && !keyword.isBlank(), DatasetEntity::getName, keyword)
                .orderByDesc(DatasetEntity::getId));

        return result.convert(this::toVO);
    }

    /**
     * 创建数据集（绑定 PUBLISHED 模板版本）。
     */
    @Transactional
    public DatasetVO create(DatasetDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验模板版本存在且为 PUBLISHED
        TemplateVersionEntity templateVersion = templateVersionMapper.selectById(dto.getTemplateVersionId());
        if (templateVersion == null || !"PUBLISHED".equals(templateVersion.getStatus())) {
            throw new BizException(ErrorCode.DATASET_TEMPLATE_VERSION_INVALID);
        }

        // 校验模板版本归属当前项目
        // 通过 template 关联查询项目
        // TODO: 需要 TemplateMapper，暂时跳过项目归属校验

        // 唯一性校验
        boolean exists = datasetMapper.exists(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getProjectId, projectId)
                .eq(DatasetEntity::getName, dto.getName()));
        if (exists) {
            throw new BizException(ErrorCode.DUPLICATE_KEY, "数据集名称已存在");
        }

        DatasetEntity entity = new DatasetEntity();
        entity.setProjectId(projectId);
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription());
        entity.setTemplateVersionId(dto.getTemplateVersionId());
        entity.setStatus("CREATING");
        entity.setEpisodeCount(0);
        entity.setFrameCount(0);
        if (dto.getSplitConfig() != null) {
            // TODO: 序列化 splitConfig
            // entity.setSplitConfig(objectMapper.writeValueAsString(dto.getSplitConfig()));
        }

        datasetMapper.insert(entity);

        // 初始化默认切分（TRAIN/VAL/TEST） - 可选
        // initDefaultSplits(entity.getId(), projectId);

        return toVO(entity);
    }

    /**
     * 数据集详情 + 统计。
     */
    public DatasetVO getDetail(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        DatasetEntity entity = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, id)
                .eq(DatasetEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toVOWithStats(entity);
    }

    /**
     * 更新数据集元数据（仅 CREATING 状态可改）。
     */
    @Transactional
    public DatasetVO update(Long id, DatasetDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();
        DatasetEntity entity = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, id)
                .eq(DatasetEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        if (!"CREATING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.DATASET_LOCKED);
        }

        // 唯一性校验
        if (dto.getName() != null && !dto.getName().equals(entity.getName())) {
            boolean exists = datasetMapper.exists(Wrappers.<DatasetEntity>lambdaQuery()
                    .eq(DatasetEntity::getProjectId, projectId)
                    .eq(DatasetEntity::getName, dto.getName())
                    .ne(DatasetEntity::getId, id));
            if (exists) {
                throw new BizException(ErrorCode.DUPLICATE_KEY, "数据集名称已存在");
            }
            entity.setName(dto.getName());
        }
        if (dto.getDescription() != null) entity.setDescription(dto.getDescription());
        if (dto.getTemplateVersionId() != null) {
            // 校验新模板版本
            TemplateVersionEntity templateVersion = templateVersionMapper.selectById(dto.getTemplateVersionId());
            if (templateVersion == null || !"PUBLISHED".equals(templateVersion.getStatus())) {
                throw new BizException(ErrorCode.DATASET_TEMPLATE_VERSION_INVALID);
            }
            entity.setTemplateVersionId(dto.getTemplateVersionId());
        }
        if (dto.getSplitConfig() != null) {
            // entity.setSplitConfig(objectMapper.writeValueAsString(dto.getSplitConfig()));
        }

        datasetMapper.updateById(entity);
        return toVO(entity);
    }

    /**
     * 归档数据集（有非终态任务不可归档）。
     */
    @Transactional
    public void archive(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        DatasetEntity entity = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, id)
                .eq(DatasetEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // TODO: 检查是否有非终态任务（task 表关联 dataset）
        // 暂时跳过

        entity.setStatus("ARCHIVED");
        datasetMapper.updateById(entity);
    }

    /**
     * Episode 列表（游标分页，排序 created_at ASC, id ASC）。
     */
    public IPage<EpisodeVO> listEpisodes(Long datasetId, String status, String sceneId, String keyword, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<EpisodeEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<EpisodeEntity> result = episodeMapper.selectPage(page, Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getDatasetId, datasetId)
                .eq(status != null && !status.isBlank(), EpisodeEntity::getStatus, status)
                .eq(sceneId != null && !sceneId.isBlank(), EpisodeEntity::getSceneId, sceneId)
                .like(keyword != null && !keyword.isBlank(), EpisodeEntity::getExternalId, keyword)
                .orderByAsc(EpisodeEntity::getCreatedAt, EpisodeEntity::getId));

        return result.convert(this::toEpisodeVO);
    }

    /**
     * 重试失败 Episode。
     */
    @Transactional
    public void retryEpisode(Long datasetId, Long episodeId) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getDatasetId, datasetId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        if (!"FAILED".equals(episode.getStatus())) {
            throw new BizException(ErrorCode.DATASET_RETRY_NOT_ALLOWED);
        }

        // 重置状态为 PENDING，由导入管道重新处理
        episode.setStatus("PENDING");
        episode.setUpdatedAt(LocalDateTime.now());
        episodeMapper.updateById(episode);

        // TODO: 触发导入管道重新处理（发送 MQ 消息）
    }

    /**
     * 场景组列表（游标分页）。
     */
    public IPage<SceneGroupVO> listScenes(Long datasetId, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<SceneGroupEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<SceneGroupEntity> result = sceneGroupMapper.selectPage(page, Wrappers.<SceneGroupEntity>lambdaQuery()
                .eq(SceneGroupEntity::getDatasetId, datasetId)
                .orderByAsc(SceneGroupEntity::getSceneId));

        return result.convert(this::toSceneGroupVO);
    }

    private DatasetVO toVO(DatasetEntity entity) {
        DatasetVO vo = new DatasetVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setName(entity.getName());
        vo.setDescription(entity.getDescription());
        vo.setTemplateVersionId(entity.getTemplateVersionId());
        vo.setStatus(entity.getStatus());
        vo.setEpisodeCount(entity.getEpisodeCount());
        vo.setFrameCount(entity.getFrameCount());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    private DatasetVO toVOWithStats(DatasetEntity entity) {
        DatasetVO vo = toVO(entity);

        // 统计场景数
        Long sceneCount = sceneGroupMapper.selectCount(Wrappers.<SceneGroupEntity>lambdaQuery()
                .eq(SceneGroupEntity::getDatasetId, entity.getId()));
        vo.setSceneCount(sceneCount.intValue());

        // 统计切分分布
        // TODO: 需要 SplitMapper 和 SplitEpisodeMapper
        // vo.setSplitDistribution(...);

        // 统计导入任务状态
        // TODO: 需要 ImportTaskMapper
        // vo.setImportTaskStatus(...);

        return vo;
    }

    private EpisodeVO toEpisodeVO(EpisodeEntity entity) {
        EpisodeVO vo = new EpisodeVO();
        vo.setId(entity.getId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setProjectId(entity.getProjectId());
        vo.setSceneId(entity.getSceneId());
        vo.setTemplateVersionId(entity.getTemplateVersionId());
        vo.setCalibrationId(entity.getCalibrationId());
        vo.setExternalId(entity.getExternalId());
        vo.setFrameCount(entity.getFrameCount());
        vo.setChannelCount(entity.getChannelCount());
        vo.setDurationSec(entity.getDurationSec());
        vo.setStatus(entity.getStatus());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    private SceneGroupVO toSceneGroupVO(SceneGroupEntity entity) {
        SceneGroupVO vo = new SceneGroupVO();
        vo.setId(entity.getId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setProjectId(entity.getProjectId());
        vo.setSceneId(entity.getSceneId());
        vo.setEpisodeCount(entity.getEpisodeCount());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }
}