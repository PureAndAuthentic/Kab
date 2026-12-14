package com.kab.module.version.service;

import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.version.dto.ExperimentCreateDTO;
import com.kab.module.version.entity.DatasetVersionEntity;
import com.kab.module.version.entity.ExperimentEntity;
import com.kab.module.version.entity.ModelVersionEntity;
import com.kab.module.version.entity.PromptVersionEntity;
import com.kab.module.version.entity.VersionLineageEntity;
import com.kab.module.version.mapper.DatasetVersionMapper;
import com.kab.module.version.mapper.ExperimentMapper;
import com.kab.module.version.mapper.ModelVersionMapper;
import com.kab.module.version.mapper.PromptVersionMapper;
import com.kab.module.version.mapper.VersionLineageMapper;
import com.kab.module.version.vo.ExperimentMatrixVO;
import com.kab.module.version.vo.ExperimentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * 消融实验服务。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.11
 * <p>简化实现：同步生成实验记录并置为 COMPARED，指标用确定性 mock 生成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExperimentService {

    private final ExperimentMapper experimentMapper;
    private final DatasetVersionMapper datasetVersionMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final PromptVersionMapper promptVersionMapper;
    private final VersionLineageMapper versionLineageMapper;

    /**
     * 创建实验矩阵（全排列）。
     */
    @Transactional
    public Map<String, Object> createExperiments(ExperimentCreateDTO dto) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        // 校验版本存在性
        List<DatasetVersionEntity> datasetVersions = datasetVersionMapper.selectBatchIds(dto.getDatasetVersionIds());
        if (datasetVersions.size() != dto.getDatasetVersionIds().size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "数据集版本不存在");
        }
        datasetVersions.forEach(v -> {
            if (!v.getProjectId().equals(projectId)) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
        });

        List<ModelVersionEntity> modelVersions = modelVersionMapper.selectBatchIds(dto.getModelVersionIds());
        if (modelVersions.size() != dto.getModelVersionIds().size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "模型版本不存在");
        }
        modelVersions.forEach(v -> {
            if (!v.getProjectId().equals(projectId)) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
        });

        List<PromptVersionEntity> promptVersions = new ArrayList<>();
        if (dto.getPromptVersionIds() != null && !dto.getPromptVersionIds().isEmpty()) {
            promptVersions = promptVersionMapper.selectBatchIds(dto.getPromptVersionIds());
            if (promptVersions.size() != dto.getPromptVersionIds().size()) {
                throw new BizException(ErrorCode.NOT_FOUND, "提示词版本不存在");
            }
            promptVersions.forEach(v -> {
                if (!v.getProjectId().equals(projectId)) {
                    throw new BizException(ErrorCode.FORBIDDEN);
                }
            });
        } else {
            // 添加一个 null 占位
            promptVersions.add(null);
        }

        // 生成矩阵：dataset × model × prompt
        int seq = 0;
        List<ExperimentEntity> experiments = new ArrayList<>();

        for (DatasetVersionEntity dv : datasetVersions) {
            for (ModelVersionEntity mv : modelVersions) {
                for (PromptVersionEntity pv : promptVersions) {
                    seq++;
                    ExperimentEntity entity = new ExperimentEntity();
                    entity.setProjectId(projectId);
                    entity.setAblationGroup(dto.getAblationGroup());
                    entity.setSeq(seq);
                    entity.setName(String.format("实验 %d: %s × %s%s",
                            seq, dv.getVersionNo(), mv.getVersionNo(),
                            pv != null ? " × " + pv.getVersionNo() : ""));
                    entity.setDatasetVersionId(dv.getId());
                    entity.setModelVersionId(mv.getId());
                    entity.setPromptVersionId(pv != null ? pv.getId() : null);
                    entity.setStatus("COMPARED"); // 简化：直接置为 COMPARED
                    entity.setMetricsJson(generateMockMetrics(dv.getId(), mv.getId(), pv != null ? pv.getId() : 0L, seq));
                    entity.setConfigSnapshot(dto.getConfigSnapshot());
                    entity.setSampleSize(dto.getSampleSize());
                    entity.setCreatedAt(LocalDateTime.now());
                    entity.setUpdatedAt(LocalDateTime.now());
                    entity.setCreatedBy(ProjectContextHolder.require().userId());
                    entity.setUpdatedBy(ProjectContextHolder.require().userId());

                    experiments.add(entity);
                }
            }
        }

        // 批量插入
        for (ExperimentEntity exp : experiments) {
            experimentMapper.insert(exp);
        }

        // 写入血缘边：实验引用版本
        for (ExperimentEntity exp : experiments) {
            addLineageEdge(projectId, "DATASET", exp.getDatasetVersionId(), "EXPERIMENT", exp.getId(), "ABLATION_COMPARED");
            addLineageEdge(projectId, "MODEL", exp.getModelVersionId(), "EXPERIMENT", exp.getId(), "ABLATION_COMPARED");
            if (exp.getPromptVersionId() != null) {
                addLineageEdge(projectId, "PROMPT", exp.getPromptVersionId(), "EXPERIMENT", exp.getId(), "ABLATION_COMPARED");
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("group", dto.getAblationGroup());
        result.put("experimentCount", experiments.size());
        return result;
    }

    /**
     * 实验列表。
     */
    public com.kab.common.api.PageResult<ExperimentVO> listExperiments(String ablationGroup, String status, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ExperimentEntity> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        com.baomidou.mybatisplus.core.metadata.IPage<ExperimentEntity> result = experimentMapper.selectPage(page,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExperimentEntity>lambdaQuery()
                        .eq(ExperimentEntity::getProjectId, projectId)
                        .eq(ablationGroup != null && !ablationGroup.isBlank(), ExperimentEntity::getAblationGroup, ablationGroup)
                        .eq(status != null && !status.isBlank(), ExperimentEntity::getStatus, status)
                        .orderByDesc(ExperimentEntity::getCreatedAt));

        List<ExperimentVO> records = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return com.kab.common.api.PageResult.of(records, nextCursor);
    }

    /**
     * 实验详情。
     */
    public ExperimentVO getExperiment(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        ExperimentEntity entity = experimentMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExperimentEntity>lambdaQuery()
                        .eq(ExperimentEntity::getId, id)
                        .eq(ExperimentEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toVO(entity);
    }

    /**
     * 矩阵对比（GET /experiments/matrix）。
     */
    public ExperimentMatrixVO getMatrix(String ablationGroup, String status) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        List<ExperimentEntity> experiments = experimentMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExperimentEntity>lambdaQuery()
                        .eq(ExperimentEntity::getProjectId, projectId)
                        .eq(ablationGroup != null && !ablationGroup.isBlank(), ExperimentEntity::getAblationGroup, ablationGroup)
                        .eq(status != null && !status.isBlank(), ExperimentEntity::getStatus, status)
                        .orderByAsc(ExperimentEntity::getSeq));

        // 预加载版本信息 - 简化版本，不使用流
        java.util.Set<Long> datasetVersionIds = new java.util.HashSet<>();
        java.util.Set<Long> modelVersionIds = new java.util.HashSet<>();
        java.util.Set<Long> promptVersionIds = new java.util.HashSet<>();
        for (ExperimentEntity exp : experiments) {
            datasetVersionIds.add(exp.getDatasetVersionId());
            modelVersionIds.add(exp.getModelVersionId());
            if (exp.getPromptVersionId() != null) {
                promptVersionIds.add(exp.getPromptVersionId());
            }
        }

        Map<Long, DatasetVersionEntity> dvMap = new java.util.HashMap<>();
        if (!datasetVersionIds.isEmpty()) {
            for (DatasetVersionEntity dv : datasetVersionMapper.selectBatchIds(new java.util.ArrayList<>(datasetVersionIds))) {
                dvMap.put(dv.getId(), dv);
            }
        }

        Map<Long, ModelVersionEntity> mvMap = new java.util.HashMap<>();
        if (!modelVersionIds.isEmpty()) {
            for (ModelVersionEntity mv : modelVersionMapper.selectBatchIds(new java.util.ArrayList<>(modelVersionIds))) {
                mvMap.put(mv.getId(), mv);
            }
        }

        Map<Long, PromptVersionEntity> pvMap = new java.util.HashMap<>();
        if (!promptVersionIds.isEmpty()) {
            for (PromptVersionEntity pv : promptVersionMapper.selectBatchIds(new java.util.ArrayList<>(promptVersionIds))) {
                pvMap.put(pv.getId(), pv);
            }
        }

        List<ExperimentMatrixVO.Row> rows = new java.util.ArrayList<>();
        for (ExperimentEntity exp : experiments) {
            ExperimentMatrixVO.Row row = new ExperimentMatrixVO.Row();
            row.setExperimentId(exp.getId());
            row.setAblationGroup(exp.getAblationGroup());
            row.setSeq(exp.getSeq());
            row.setName(exp.getName());

            DatasetVersionEntity dv = dvMap.get(exp.getDatasetVersionId());
            row.setDatasetVersionNo(dv != null ? dv.getVersionNo() : "");

            ModelVersionEntity mv = mvMap.get(exp.getModelVersionId());
            row.setModelVersionNo(mv != null ? mv.getVersionNo() : "");

            String promptVersionNo = "";
            if (exp.getPromptVersionId() != null) {
                PromptVersionEntity pv = pvMap.get(exp.getPromptVersionId());
                if (pv != null) {
                    promptVersionNo = pv.getVersionNo();
                }
            }
            row.setPromptVersionNo(promptVersionNo);
            row.setStatus(exp.getStatus());

            // 解析指标
            Map<String, Double> metrics = parseMetrics(exp.getMetricsJson());
            row.setMetrics(metrics);
            row.setBestFlags(new java.util.HashMap<>());
            rows.add(row);
        }

        // 计算 bestFlags：idSwitch 越小越优，其余越大越优
        if (!rows.isEmpty()) {
            String[] metricNames = {"map2d", "map3d", "idSwitch", "oks", "miou", "attrAcc"};
            for (String metric : metricNames) {
                boolean smallerIsBetter = "idSwitch".equals(metric);
                Double bestValue = null;
                for (ExperimentMatrixVO.Row row : rows) {
                    Double val = row.getMetrics().get(metric);
                    if (val != null) {
                        if (bestValue == null) {
                            bestValue = val;
                        } else if (smallerIsBetter) {
                            if (val < bestValue) bestValue = val;
                        } else {
                            if (val > bestValue) bestValue = val;
                        }
                    }
                }

                if (bestValue != null) {
                    for (ExperimentMatrixVO.Row row : rows) {
                        Double val = row.getMetrics().get(metric);
                        boolean isBest = val != null && val.equals(bestValue);
                        row.getBestFlags().put(metric, isBest);
                    }
                }
            }
        }

        ExperimentMatrixVO vo = new ExperimentMatrixVO();
        vo.setColumns(List.of("map2d", "map3d", "idSwitch", "oks", "miou", "attrAcc"));
        vo.setRows(rows);
        return vo;
    }

    private void addLineageEdge(Long projectId, String sourceType, Long sourceId,
                                String targetType, Long targetId, String relationType) {
        VersionLineageEntity edge = new VersionLineageEntity();
        edge.setProjectId(projectId);
        edge.setSourceType(sourceType);
        edge.setSourceId(sourceId);
        edge.setTargetType(targetType);
        edge.setTargetId(targetId);
        edge.setRelationType(relationType);
        edge.setCreatedAt(LocalDateTime.now());
        versionLineageMapper.insert(edge);
    }

    /**
     * 生成确定性 mock 指标。
     * 使用 seed 保证可复现。
     */
    private String generateMockMetrics(Long datasetVersionId, Long modelVersionId, Long promptVersionId, int seq) {
        // 组合 seed：确保同一组合产生相同指标，不同组合产生不同指标
        long seed = datasetVersionId * 1000000L + modelVersionId * 1000L + promptVersionId * 10L + seq;
        Random random = new Random(seed);

        double map2d = 0.65 + random.nextDouble() * 0.15; // 0.65-0.80
        double map3d = 0.55 + random.nextDouble() * 0.20; // 0.55-0.75
        double idSwitch = 0.05 + random.nextDouble() * 0.25; // 0.05-0.30（越小越好）
        double oks = 0.70 + random.nextDouble() * 0.15; // 0.70-0.85
        double miou = 0.40 + random.nextDouble() * 0.25; // 0.40-0.65
        double attrAcc = 0.80 + random.nextDouble() * 0.15; // 0.80-0.95

        return String.format(
                "{\"map2d\":%.4f,\"map3d\":%.4f,\"idSwitch\":%.4f,\"oks\":%.4f,\"miou\":%.4f,\"attrAcc\":%.4f}",
                map2d, map3d, idSwitch, oks, miou, attrAcc);
    }

    private Map<String, Double> parseMetrics(String metricsJson) {
        Map<String, Double> metrics = new HashMap<>();
        if (metricsJson == null || metricsJson.isBlank()) {
            return metrics;
        }
        try {
            // 简单解析 JSON（生产环境建议用 Jackson）
            String json = metricsJson.trim();
            if (json.startsWith("{") && json.endsWith("}")) {
                json = json.substring(1, json.length() - 1);
                String[] pairs = json.split(",");
                for (String pair : pairs) {
                    String[] kv = pair.split(":");
                    if (kv.length == 2) {
                        String key = kv[0].trim().replace("\"", "");
                        double value = Double.parseDouble(kv[1].trim());
                        metrics.put(key, value);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse metrics JSON: {}", metricsJson);
        }
        return metrics;
    }

    private ExperimentVO toVO(ExperimentEntity entity) {
        ExperimentVO vo = new ExperimentVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setAblationGroup(entity.getAblationGroup());
        vo.setSeq(entity.getSeq());
        vo.setName(entity.getName());
        vo.setDatasetVersionId(entity.getDatasetVersionId());
        vo.setModelVersionId(entity.getModelVersionId());
        vo.setPromptVersionId(entity.getPromptVersionId());
        vo.setStatus(entity.getStatus());
        vo.setMetricsJson(entity.getMetricsJson());
        vo.setConfigSnapshot(entity.getConfigSnapshot());
        vo.setSampleSize(entity.getSampleSize());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }
}