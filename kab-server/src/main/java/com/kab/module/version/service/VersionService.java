package com.kab.module.version.service;

import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.version.dto.DatasetVersionCreateDTO;
import com.kab.module.version.dto.ModelVersionCreateDTO;
import com.kab.module.version.dto.PromptVersionCreateDTO;
import com.kab.module.version.entity.DatasetVersionEntity;
import com.kab.module.version.entity.ModelVersionEntity;
import com.kab.module.version.entity.PromptVersionEntity;
import com.kab.module.version.mapper.DatasetVersionMapper;
import com.kab.module.version.mapper.ModelVersionMapper;
import com.kab.module.version.mapper.PromptVersionMapper;
import com.kab.module.version.vo.DatasetVersionVO;
import com.kab.module.version.vo.ModelVersionVO;
import com.kab.module.version.vo.PromptVersionVO;
import com.kab.module.version.vo.VersionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 版本服务（数据集版本、模型版本、提示词版本统一管理）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionService {

    private final DatasetVersionMapper datasetVersionMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final PromptVersionMapper promptVersionMapper;

    /**
     * 创建数据集版本。
     */
    @Transactional
    public DatasetVersionVO createDatasetVersion(DatasetVersionCreateDTO dto) {
        log.debug("DTO received: episodeCount={}, frameCount={}, sceneCount={}",
                dto.getEpisodeCount(), dto.getFrameCount(), dto.getSceneCount());
        Long projectId = ProjectContextHolder.require().requireProjectId();

        // 生成版本号
        String versionNo = generateDatasetVersionNo(projectId, dto.getVersionType());

        DatasetVersionEntity entity = new DatasetVersionEntity();
        entity.setProjectId(projectId);
        entity.setVersionNo(versionNo);
        entity.setVersionType(dto.getVersionType());
        entity.setName(dto.getName() != null ? dto.getName() : versionNo);
        entity.setDatasetId(dto.getDatasetId());
        entity.setTemplateVersionId(dto.getTemplateVersionId());
        entity.setCalibrationId(dto.getCalibrationId());
        entity.setSplitId(dto.getSplitId());
        entity.setEpisodeCount(dto.getEpisodeCount() != null ? dto.getEpisodeCount() : 0);
        entity.setFrameCount(dto.getFrameCount() != null ? dto.getFrameCount() : 0);
        entity.setSceneCount(dto.getSceneCount() != null ? dto.getSceneCount() : 0);
        entity.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "PROJECT_SHARED");
        entity.setStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setCreatedBy(ProjectContextHolder.require().userId());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());

        datasetVersionMapper.insert(entity);

        return toDatasetVO(entity);
    }

    /**
     * 创建模型版本。
     */
    @Transactional
    public ModelVersionVO createModelVersion(ModelVersionCreateDTO dto) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        // 生成版本号
        String versionNo = generateModelVersionNo(projectId, dto.getVersionType());

        ModelVersionEntity entity = new ModelVersionEntity();
        entity.setProjectId(projectId);
        entity.setVersionNo(versionNo);
        entity.setVersionType(dto.getVersionType());
        entity.setName(dto.getName());
        entity.setFramework(dto.getFramework());
        entity.setWeightsPath(dto.getWeightsPath());
        entity.setSha256(dto.getSha256());
        entity.setHyperparams(dto.getHyperparams());
        entity.setSourceDatasetVersionId(dto.getSourceDatasetVersionId());
        entity.setTrainingJobRef(dto.getTrainingJobRef());
        entity.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "PROJECT_SHARED");
        entity.setStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setCreatedBy(ProjectContextHolder.require().userId());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());

        modelVersionMapper.insert(entity);

        return toModelVO(entity);
    }

    /**
     * 创建提示词版本。
     */
    @Transactional
    public PromptVersionVO createPromptVersion(PromptVersionCreateDTO dto) {
        Long projectId = ProjectContextHolder.require().requireProjectId();

        // 生成版本号
        String versionNo = generatePromptVersionNo(projectId);

        PromptVersionEntity entity = new PromptVersionEntity();
        entity.setProjectId(projectId);
        entity.setVersionNo(versionNo);
        entity.setName(dto.getName());
        entity.setContent(dto.getContent());
        entity.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "PROJECT_SHARED");
        entity.setStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setCreatedBy(ProjectContextHolder.require().userId());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());

        promptVersionMapper.insert(entity);

        return toPromptVO(entity);
    }

    /**
     * 统一版本列表（GET /versions）。
     */
    public List<VersionVO> listVersions(String type, String status, String visibility) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        List<VersionVO> result = new ArrayList<>();

        // 数据集版本 (A/B)
        if (type == null || "A".equals(type) || "B".equals(type)) {
            List<DatasetVersionEntity> list = datasetVersionMapper.selectList(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                            .eq(DatasetVersionEntity::getProjectId, projectId)
                            .eq(type != null && (type.equals("A") || type.equals("B")), DatasetVersionEntity::getVersionType, type)
                            .eq(status != null, DatasetVersionEntity::getStatus, status)
                            .eq(visibility != null, DatasetVersionEntity::getVisibility, visibility)
                            .orderByDesc(DatasetVersionEntity::getCreatedAt)
            );
            result.addAll(list.stream().map(this::toVersionVO).collect(Collectors.toList()));
        }

        // 模型版本 (C/D)
        if (type == null || "C".equals(type) || "D".equals(type)) {
            List<ModelVersionEntity> list = modelVersionMapper.selectList(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                            .eq(ModelVersionEntity::getProjectId, projectId)
                            .eq(type != null && (type.equals("C") || type.equals("D")), ModelVersionEntity::getVersionType, type)
                            .eq(status != null, ModelVersionEntity::getStatus, status)
                            .eq(visibility != null, ModelVersionEntity::getVisibility, visibility)
                            .orderByDesc(ModelVersionEntity::getCreatedAt)
            );
            result.addAll(list.stream().map(this::toVersionVO).collect(Collectors.toList()));
        }

        // 提示词版本 (E)
        if (type == null || "E".equals(type)) {
            List<PromptVersionEntity> list = promptVersionMapper.selectList(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                            .eq(PromptVersionEntity::getProjectId, projectId)
                            .eq(status != null, PromptVersionEntity::getStatus, status)
                            .eq(visibility != null, PromptVersionEntity::getVisibility, visibility)
                            .orderByDesc(PromptVersionEntity::getCreatedAt)
            );
            result.addAll(list.stream().map(this::toVersionVO).collect(Collectors.toList()));
        }

        // 按创建时间倒序
        result.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        return result;
    }

    /**
     * 获取数据集版本详情。
     */
    public DatasetVersionVO getDatasetVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        DatasetVersionEntity entity = datasetVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                        .eq(DatasetVersionEntity::getId, id)
                        .eq(DatasetVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toDatasetVO(entity);
    }

    /**
     * 获取模型版本详情。
     */
    public ModelVersionVO getModelVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        ModelVersionEntity entity = modelVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                        .eq(ModelVersionEntity::getId, id)
                        .eq(ModelVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toModelVO(entity);
    }

    /**
     * 获取提示词版本详情。
     */
    public PromptVersionVO getPromptVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        PromptVersionEntity entity = promptVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                        .eq(PromptVersionEntity::getId, id)
                        .eq(PromptVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toPromptVO(entity);
    }

    /**
     * 归档版本。
     */
    @Transactional
    public void archiveDatasetVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        DatasetVersionEntity entity = datasetVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                        .eq(DatasetVersionEntity::getId, id)
                        .eq(DatasetVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        entity.setStatus("ARCHIVED");
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());
        datasetVersionMapper.updateById(entity);
    }

    @Transactional
    public void archiveModelVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        ModelVersionEntity entity = modelVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                        .eq(ModelVersionEntity::getId, id)
                        .eq(ModelVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        entity.setStatus("ARCHIVED");
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());
        modelVersionMapper.updateById(entity);
    }

    @Transactional
    public void archivePromptVersion(Long id) {
        Long projectId = ProjectContextHolder.require().requireProjectId();
        PromptVersionEntity entity = promptVersionMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                        .eq(PromptVersionEntity::getId, id)
                        .eq(PromptVersionEntity::getProjectId, projectId)
        );
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        entity.setStatus("ARCHIVED");
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setUpdatedBy(ProjectContextHolder.require().userId());
        promptVersionMapper.updateById(entity);
    }

    private String generateDatasetVersionNo(Long projectId, String versionType) {
        // 简化版本号生成：v{M}.{m}-exp{ID}
        int major = 1;
        long count = datasetVersionMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<DatasetVersionEntity>lambdaQuery()
                        .eq(DatasetVersionEntity::getProjectId, projectId)
        );
        int minor = (int) (count + 1);
        return String.format("v%d.%d", major, minor);
    }

    private String generateModelVersionNo(Long projectId, String versionType) {
        int major = 1;
        long count = modelVersionMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ModelVersionEntity>lambdaQuery()
                        .eq(ModelVersionEntity::getProjectId, projectId)
        );
        int minor = (int) (count + 1);
        String suffix = "D".equals(versionType) ? "-abl" : "";
        return String.format("v%d.%d%s%02d", major, minor, suffix, minor);
    }

    private String generatePromptVersionNo(Long projectId) {
        int major = 1;
        long count = promptVersionMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<PromptVersionEntity>lambdaQuery()
                        .eq(PromptVersionEntity::getProjectId, projectId)
        );
        int minor = (int) (count + 1);
        return String.format("v%d.%d", major, minor);
    }

    private DatasetVersionVO toDatasetVO(DatasetVersionEntity entity) {
        DatasetVersionVO vo = new DatasetVersionVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setVersionNo(entity.getVersionNo());
        vo.setVersionType(entity.getVersionType());
        vo.setName(entity.getName());
        vo.setDatasetId(entity.getDatasetId());
        vo.setTemplateVersionId(entity.getTemplateVersionId());
        vo.setCalibrationId(entity.getCalibrationId());
        vo.setSplitId(entity.getSplitId());
        vo.setEpisodeCount(entity.getEpisodeCount());
        vo.setFrameCount(entity.getFrameCount());
        vo.setSceneCount(entity.getSceneCount());
        vo.setVisibility(entity.getVisibility());
        vo.setStatus(entity.getStatus());
        vo.setReflowTraceId(entity.getReflowTraceId());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }

    private ModelVersionVO toModelVO(ModelVersionEntity entity) {
        ModelVersionVO vo = new ModelVersionVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setVersionNo(entity.getVersionNo());
        vo.setVersionType(entity.getVersionType());
        vo.setName(entity.getName());
        vo.setFramework(entity.getFramework());
        vo.setWeightsPath(entity.getWeightsPath());
        vo.setSha256(entity.getSha256());
        vo.setHyperparams(entity.getHyperparams());
        vo.setSourceDatasetVersionId(entity.getSourceDatasetVersionId());
        vo.setTrainingJobRef(entity.getTrainingJobRef());
        vo.setVisibility(entity.getVisibility());
        vo.setStatus(entity.getStatus());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }

    private PromptVersionVO toPromptVO(PromptVersionEntity entity) {
        PromptVersionVO vo = new PromptVersionVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setVersionNo(entity.getVersionNo());
        vo.setName(entity.getName());
        vo.setContent(entity.getContent());
        vo.setVisibility(entity.getVisibility());
        vo.setStatus(entity.getStatus());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }

    private VersionVO toVersionVO(DatasetVersionEntity entity) {
        VersionVO vo = new VersionVO();
        vo.setId(entity.getId());
        vo.setType(entity.getVersionType());
        vo.setVersionNo(entity.getVersionNo());
        vo.setName(entity.getName());
        vo.setStatus(entity.getStatus());
        vo.setVisibility(entity.getVisibility());
        vo.setDatasetId(entity.getDatasetId());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }

    private VersionVO toVersionVO(ModelVersionEntity entity) {
        VersionVO vo = new VersionVO();
        vo.setId(entity.getId());
        vo.setType(entity.getVersionType());
        vo.setVersionNo(entity.getVersionNo());
        vo.setName(entity.getName());
        vo.setStatus(entity.getStatus());
        vo.setVisibility(entity.getVisibility());
        vo.setFramework(entity.getFramework());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }

    private VersionVO toVersionVO(PromptVersionEntity entity) {
        VersionVO vo = new VersionVO();
        vo.setId(entity.getId());
        vo.setType("E");
        vo.setVersionNo(entity.getVersionNo());
        vo.setName(entity.getName());
        vo.setStatus(entity.getStatus());
        vo.setVisibility(entity.getVisibility());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(ZoneOffset.UTC) : null);
        return vo;
    }
}