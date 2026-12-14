package com.kab.module.dataset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.dataset.dto.SplitDTO;
import com.kab.module.dataset.entity.DatasetEntity;
import com.kab.module.dataset.entity.EpisodeEntity;
import com.kab.module.dataset.entity.SceneGroupEntity;
import com.kab.module.dataset.entity.SplitEntity;
import com.kab.module.dataset.entity.SplitEpisodeEntity;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.dataset.mapper.EpisodeMapper;
import com.kab.module.dataset.mapper.SceneGroupMapper;
import com.kab.module.dataset.mapper.SplitEpisodeMapper;
import com.kab.module.dataset.mapper.SplitMapper;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.SplitVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * 切分服务（防泄漏按 scene_id 分组）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 splits 接口
 * <p>决策 19：按 scene_id 分组防泄漏
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SplitService {

    private final SplitMapper splitMapper;
    private final SplitEpisodeMapper splitEpisodeMapper;
    private final DatasetMapper datasetMapper;
    private final EpisodeMapper episodeMapper;
    private final SceneGroupMapper sceneGroupMapper;

    /**
     * 切分列表。
     */
    public IPage<SplitVO> list(Long datasetId, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<SplitEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<SplitEntity> result = splitMapper.selectPage(page, Wrappers.<SplitEntity>lambdaQuery()
                .eq(SplitEntity::getDatasetId, datasetId)
                .orderByAsc(SplitEntity::getId));

        return result.convert(this::toVO);
    }

    /**
     * 生成/重新生成切分（按 scene_id 分组防泄漏）。
     */
    @Transactional
    public List<SplitVO> generate(Long datasetId, SplitDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验数据集归属
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, datasetId)
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 检查是否已有任务引用该数据集的切分（若有则不可重生成）
        // TODO: 需要 TaskMapper 检查
        // 暂时跳过

        // 删除现有切分及关联
        List<SplitEntity> existingSplits = splitMapper.selectList(Wrappers.<SplitEntity>lambdaQuery()
                .eq(SplitEntity::getDatasetId, datasetId));
        for (SplitEntity split : existingSplits) {
            splitEpisodeMapper.delete(Wrappers.<SplitEpisodeEntity>lambdaQuery()
                    .eq(SplitEpisodeEntity::getSplitId, split.getId()));
        }
        splitMapper.delete(Wrappers.<SplitEntity>lambdaQuery()
                .eq(SplitEntity::getDatasetId, datasetId));

        // 获取所有 READY 状态的 Episode
        List<EpisodeEntity> episodes = episodeMapper.selectList(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getDatasetId, datasetId)
                .eq(EpisodeEntity::getStatus, "READY"));

        if (episodes.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "数据集中无 READY 状态的 Episode");
        }

        List<SplitVO> result;

        if ("RATIO".equals(dto.getSplitType())) {
            result = generateByRatio(datasetId, projectId, episodes, dto.getRatio());
        } else if ("MANUAL".equals(dto.getSplitType())) {
            result = generateManual(datasetId, projectId, episodes, dto.getManualEpisodeIds());
        } else {
            throw new BizException(ErrorCode.PARAM_INVALID, "切分类型必须为 RATIO 或 MANUAL");
        }

        return result;
    }

    /**
     * 按比例生成切分（按 scene_id 分组，防泄漏）。
     */
    private List<SplitVO> generateByRatio(Long datasetId, Long projectId,
                                          List<EpisodeEntity> episodes, BigDecimal trainRatio) {
        // 按 scene_id 分组
        Map<String, List<EpisodeEntity>> sceneGroups = episodes.stream()
                .collect(Collectors.groupingBy(e -> e.getSceneId() != null ? e.getSceneId() : "unknown"));

        // 打乱场景组顺序
        List<List<EpisodeEntity>> groupList = new java.util.ArrayList<>(sceneGroups.values());
        java.util.Collections.shuffle(groupList, new Random());

        // 计算各切分应分配的 Episode 数
        int totalEpisodes = episodes.size();
        int trainCount = (int) Math.round(totalEpisodes * trainRatio.doubleValue());
        int remaining = totalEpisodes - trainCount;
        int valCount = remaining / 2;
        int testCount = remaining - valCount;

        // 分配 Episode 到切分
        Map<String, List<EpisodeEntity>> splitAssignment = new java.util.LinkedHashMap<>();
        splitAssignment.put("TRAIN", new java.util.ArrayList<>());
        splitAssignment.put("VAL", new java.util.ArrayList<>());
        splitAssignment.put("TEST", new java.util.ArrayList<>());

        int assigned = 0;
        for (List<EpisodeEntity> group : groupList) {
            String targetSplit;
            if (assigned < trainCount) {
                targetSplit = "TRAIN";
            } else if (assigned < trainCount + valCount) {
                targetSplit = "VAL";
            } else {
                targetSplit = "TEST";
            }
            splitAssignment.get(targetSplit).addAll(group);
            assigned += group.size();
        }

        // 创建切分记录并关联 Episode
        return createSplitsAndAssociate(datasetId, projectId, splitAssignment);
    }

    /**
     * 手动指定 Episode 生成切分。
     */
    private List<SplitVO> generateManual(Long datasetId, Long projectId,
                                         List<EpisodeEntity> allEpisodes, List<Long> manualEpisodeIds) {
        if (manualEpisodeIds == null || manualEpisodeIds.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "MANUAL 类型必须指定 manualEpisodeIds");
        }

        Map<Long, EpisodeEntity> episodeMap = allEpisodes.stream()
                .collect(Collectors.toMap(EpisodeEntity::getId, e -> e));

        Map<String, List<EpisodeEntity>> splitAssignment = new java.util.LinkedHashMap<>();
        splitAssignment.put("TRAIN", new java.util.ArrayList<>());
        splitAssignment.put("VAL", new java.util.ArrayList<>());
        splitAssignment.put("TEST", new java.util.ArrayList<>());

        // 简单分配：按顺序均分
        int perSplit = manualEpisodeIds.size() / 3;
        int remainder = manualEpisodeIds.size() % 3;

        int idx = 0;
        for (int i = 0; i < 3; i++) {
            String splitName = i == 0 ? "TRAIN" : (i == 1 ? "VAL" : "TEST");
            int count = perSplit + (i < remainder ? 1 : 0);
            for (int j = 0; j < count && idx < manualEpisodeIds.size(); j++, idx++) {
                EpisodeEntity ep = episodeMap.get(manualEpisodeIds.get(idx));
                if (ep != null) {
                    splitAssignment.get(splitName).add(ep);
                }
            }
        }

        return createSplitsAndAssociate(datasetId, projectId, splitAssignment);
    }

    /**
     * 创建切分记录并关联 Episode。
     */
    private List<SplitVO> createSplitsAndAssociate(Long datasetId, Long projectId,
                                                   Map<String, List<EpisodeEntity>> splitAssignment) {
        List<SplitVO> result = new java.util.ArrayList<>();

        for (Map.Entry<String, List<EpisodeEntity>> entry : splitAssignment.entrySet()) {
            String splitName = entry.getKey();
            List<EpisodeEntity> assignedEpisodes = entry.getValue();

            SplitEntity split = new SplitEntity();
            split.setDatasetId(datasetId);
            split.setProjectId(projectId);
            split.setSplitName(splitName);
            split.setSplitType(splitAssignment.size() > 1 ? "RATIO" : "MANUAL");
            split.setRatio(null); // 可选：记录实际比例
            split.setEpisodeCount(assignedEpisodes.size());
            splitMapper.insert(split);

            // 批量关联 Episode
            for (EpisodeEntity ep : assignedEpisodes) {
                SplitEpisodeEntity se = new SplitEpisodeEntity();
                se.setSplitId(split.getId());
                se.setEpisodeId(ep.getId());
                splitEpisodeMapper.insert(se);
            }

            result.add(toVO(split));
        }

        return result;
    }

    /**
     * 切分内 Episode 列表。
     */
    public IPage<EpisodeVO> listSplitEpisodes(Long splitId, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验切分归属
        SplitEntity split = splitMapper.selectOne(Wrappers.<SplitEntity>lambdaQuery()
                .eq(SplitEntity::getId, splitId)
                .eq(SplitEntity::getProjectId, projectId));
        if (split == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<SplitEpisodeEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        // 查询关联的 Episode ID
        IPage<SplitEpisodeEntity> sePage = splitEpisodeMapper.selectPage(page, Wrappers.<SplitEpisodeEntity>lambdaQuery()
                .eq(SplitEpisodeEntity::getSplitId, splitId)
                .orderByAsc(SplitEpisodeEntity::getId));

        List<Long> episodeIds = sePage.getRecords().stream()
                .map(SplitEpisodeEntity::getEpisodeId)
                .collect(Collectors.toList());

        if (episodeIds.isEmpty()) {
            return new Page<>(page.getCurrent(), page.getSize(), 0).convert(e -> {
                EpisodeVO vo = new EpisodeVO();
                return vo;
            });
        }

        // 查询 Episode 详情
        List<EpisodeEntity> episodes = episodeMapper.selectBatchIds(episodeIds);
        Map<Long, EpisodeEntity> episodeMap = episodes.stream()
                .collect(Collectors.toMap(EpisodeEntity::getId, e -> e));

        List<EpisodeVO> episodeVOs = episodeIds.stream()
                .map(episodeMap::get)
                .filter(e -> e != null)
                .map(this::toEpisodeVO)
                .collect(Collectors.toList());

        Page<EpisodeVO> resultPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        resultPage.setRecords(episodeVOs);
        return resultPage;
    }

    private SplitVO toVO(SplitEntity entity) {
        SplitVO vo = new SplitVO();
        vo.setId(entity.getId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setProjectId(entity.getProjectId());
        vo.setSplitName(entity.getSplitName());
        vo.setSplitType(entity.getSplitType());
        vo.setRatio(entity.getRatio());
        vo.setEpisodeCount(entity.getEpisodeCount());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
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
}