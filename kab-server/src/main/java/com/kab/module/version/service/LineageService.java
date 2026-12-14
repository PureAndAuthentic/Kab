package com.kab.module.version.service;

import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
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
import com.kab.module.version.vo.VersionTraceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 版本血缘服务。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10 GET /versions/trace
 * <p>简化实现：只返回直接相关的节点和边，不做递归深度遍历。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LineageService {

    private final VersionLineageMapper versionLineageMapper;
    private final DatasetVersionMapper datasetVersionMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final PromptVersionMapper promptVersionMapper;
    private final ExperimentMapper experimentMapper;

    /**
     * 获取版本血缘图。
     *
     * @param type 版本类型：DATASET/MODEL/PROMPT/EXPERIMENT
     * @param id   版本/实验 ID
     * @param depth 遍历深度（简化实现忽略，只返回直接关联）
     */
    public VersionTraceVO getTrace(String type, Long id, Integer depth) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        // 验证源节点存在
        validateSourceNode(projectId, type, id);

        // 查询直接相关的边（前驱 + 后继）
        List<VersionLineageEntity> edges = versionLineageMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<VersionLineageEntity>lambdaQuery()
                        .eq(VersionLineageEntity::getProjectId, projectId)
                        .and(w -> w
                                .eq(VersionLineageEntity::getSourceType, type).eq(VersionLineageEntity::getSourceId, id)
                                .or()
                                .eq(VersionLineageEntity::getTargetType, type).eq(VersionLineageEntity::getTargetId, id))
        );

        // 收集所有涉及的节点 ID
        Set<String> nodeKeys = new HashSet<>();
        nodeKeys.add(type + ":" + id);
        for (VersionLineageEntity edge : edges) {
            nodeKeys.add(edge.getSourceType() + ":" + edge.getSourceId());
            nodeKeys.add(edge.getTargetType() + ":" + edge.getTargetId());
        }

        // 批量加载节点信息
        Map<String, VersionTraceVO.Node> nodes = new HashMap<>();
        for (String key : nodeKeys) {
            String[] parts = key.split(":");
            String nodeType = parts[0];
            Long nodeId = Long.parseLong(parts[1]);
            VersionTraceVO.Node node = loadNode(projectId, nodeType, nodeId);
            if (node != null) {
                nodes.put(key, node);
            }
        }

        // 构建边列表
        List<VersionTraceVO.Edge> edgeList = edges.stream().map(edge -> {
            VersionTraceVO.Edge e = new VersionTraceVO.Edge();
            e.setSource(edge.getSourceId());
            e.setTarget(edge.getTargetId());
            e.setRelationType(edge.getRelationType());
            return e;
        }).collect(Collectors.toList());

        VersionTraceVO vo = new VersionTraceVO();
        vo.setNodes(new ArrayList<>(nodes.values()));
        vo.setEdges(edgeList);
        return vo;
    }

    private void validateSourceNode(Long projectId, String type, Long id) {
        boolean exists = switch (type) {
            case "DATASET" -> datasetVersionMapper.selectOne(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                            .eq(DatasetVersionEntity::getId, id).eq(DatasetVersionEntity::getProjectId, projectId)) != null;
            case "MODEL" -> modelVersionMapper.selectOne(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                            .eq(ModelVersionEntity::getId, id).eq(ModelVersionEntity::getProjectId, projectId)) != null;
            case "PROMPT" -> promptVersionMapper.selectOne(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                            .eq(PromptVersionEntity::getId, id).eq(PromptVersionEntity::getProjectId, projectId)) != null;
            case "EXPERIMENT" -> experimentMapper.selectOne(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExperimentEntity>lambdaQuery()
                            .eq(ExperimentEntity::getId, id).eq(ExperimentEntity::getProjectId, projectId)) != null;
            default -> false;
        };
        if (!exists) {
            throw new BizException(ErrorCode.NOT_FOUND, "源节点不存在");
        }
    }

    private VersionTraceVO.Node loadNode(Long projectId, String type, Long id) {
        VersionTraceVO.Node node = new VersionTraceVO.Node();
        node.setId(id);
        node.setType(type);

        switch (type) {
            case "DATASET" -> {
                DatasetVersionEntity dv = datasetVersionMapper.selectOne(
                        com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                                .eq(DatasetVersionEntity::getId, id).eq(DatasetVersionEntity::getProjectId, projectId));
                if (dv != null) {
                    node.setLabel(dv.getVersionNo());
                    node.setStatus(dv.getStatus());
                }
            }
            case "MODEL" -> {
                ModelVersionEntity mv = modelVersionMapper.selectOne(
                        com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                                .eq(ModelVersionEntity::getId, id).eq(ModelVersionEntity::getProjectId, projectId));
                if (mv != null) {
                    node.setLabel(mv.getVersionNo());
                    node.setStatus(mv.getStatus());
                }
            }
            case "PROMPT" -> {
                PromptVersionEntity pv = promptVersionMapper.selectOne(
                        com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                                .eq(PromptVersionEntity::getId, id).eq(PromptVersionEntity::getProjectId, projectId));
                if (pv != null) {
                    node.setLabel(pv.getVersionNo());
                    node.setStatus(pv.getStatus());
                }
            }
            case "EXPERIMENT" -> {
                ExperimentEntity exp = experimentMapper.selectOne(
                        com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExperimentEntity>lambdaQuery()
                                .eq(ExperimentEntity::getId, id).eq(ExperimentEntity::getProjectId, projectId));
                if (exp != null) {
                    node.setLabel(exp.getName());
                    node.setStatus(exp.getStatus());
                }
            }
            default -> {
                return null;
            }
        }
        return node;
    }
}