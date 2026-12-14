package com.kab.module.dataset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.dataset.entity.DatasetEntity;
import com.kab.module.dataset.entity.EpisodeEntity;
import com.kab.module.dataset.entity.SceneGroupEntity;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.dataset.mapper.EpisodeMapper;
import com.kab.module.dataset.mapper.SceneGroupMapper;
import com.kab.module.dataset.vo.SceneGroupVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 场景组服务（按 scene_id 分组防泄漏）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets/{id}/scenes 接口
 * <p>决策 19：按 scene_id 分组防泄漏
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SceneGroupService {

    private final SceneGroupMapper sceneGroupMapper;
    private final DatasetMapper datasetMapper;
    private final EpisodeMapper episodeMapper;

    /**
     * 场景组列表（游标分页）。
     */
    public IPage<SceneGroupVO> list(Long datasetId, Long cursor, Integer limit) {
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

        return result.convert(this::toVO);
    }

    /**
     * 同步场景组（从 Episode 的 scene_id 自动聚合生成/更新）。
     *
     * <p>导入管道完成后调用，按 Episode 的 scene_id 聚合生成场景组。
     */
    @Transactional
    public List<SceneGroupVO> sync(Long datasetId) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 获取该数据集所有 Episode 的 scene_id 统计
        List<EpisodeEntity> episodes = episodeMapper.selectList(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getDatasetId, datasetId));

        Map<String, Long> sceneCountMap = episodes.stream()
                .filter(e -> e.getSceneId() != null && !e.getSceneId().isBlank())
                .collect(Collectors.groupingBy(EpisodeEntity::getSceneId, Collectors.counting()));

        // 删除现有场景组
        sceneGroupMapper.delete(Wrappers.<SceneGroupEntity>lambdaQuery()
                .eq(SceneGroupEntity::getDatasetId, datasetId));

        // 批量创建新场景组
        List<SceneGroupVO> result = new java.util.ArrayList<>();
        for (Map.Entry<String, Long> entry : sceneCountMap.entrySet()) {
            SceneGroupEntity entity = new SceneGroupEntity();
            entity.setDatasetId(datasetId);
            entity.setProjectId(projectId);
            entity.setSceneId(entry.getKey());
            entity.setEpisodeCount(entry.getValue().intValue());
            sceneGroupMapper.insert(entity);
            result.add(toVO(entity));
        }

        return result;
    }

    private SceneGroupVO toVO(SceneGroupEntity entity) {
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