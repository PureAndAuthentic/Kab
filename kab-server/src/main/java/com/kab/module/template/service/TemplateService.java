package com.kab.module.template.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.template.dto.FieldOptionDTO;
import com.kab.module.template.dto.TemplateDTO;
import com.kab.module.template.dto.TemplateFieldDTO;
import com.kab.module.template.dto.TemplateImportDTO;
import com.kab.module.template.entity.TemplateEntity;
import com.kab.module.template.entity.TemplateFieldEntity;
import com.kab.module.template.entity.TemplateVersionEntity;
import com.kab.module.template.mapper.CategoryMapper;
import com.kab.module.template.mapper.TemplateFieldMapper;
import com.kab.module.template.mapper.TemplateMapper;
import com.kab.module.template.mapper.TemplateVersionMapper;
import com.kab.module.template.vo.CategoryVO;
import com.kab.module.template.vo.TemplateExportVO;
import com.kab.module.template.vo.TemplateFieldVO;
import com.kab.module.template.vo.TemplateVO;
import com.kab.module.template.vo.TemplateVersionSimpleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 模板服务（逻辑实体，含版本管理）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 templates 接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateService {

    private final TemplateMapper templateMapper;
    private final TemplateVersionMapper templateVersionMapper;
    private final TemplateFieldMapper templateFieldMapper;
    private final CategoryMapper categoryMapper;
    private final TemplateVersionService templateVersionService;
    private final CategoryService categoryService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 模板列表（游标分页，含当前版本概要）。
     */
    public IPage<TemplateVO> list(String keyword, String status, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 游标分页：cursor = id，倒序
        Page<TemplateEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<TemplateEntity> result = templateMapper.selectPage(page, Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getProjectId, projectId)
                .like(keyword != null && !keyword.isBlank(), TemplateEntity::getName, keyword)
                .eq(status != null && !status.isBlank(), TemplateEntity::getStatus, status)
                .orderByDesc(TemplateEntity::getId));

        return result.convert(this::toVOWithCurrentVersion);
    }

    /**
     * 创建模板并初始草稿版本 v1。
     */
    @Transactional
    public TemplateVO create(TemplateDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 唯一性校验
        boolean exists = templateMapper.exists(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getProjectId, projectId)
                .eq(TemplateEntity::getName, dto.getName()));
        if (exists) {
            throw new BizException(ErrorCode.DUPLICATE_KEY, "模板名已存在");
        }

        TemplateEntity entity = new TemplateEntity();
        entity.setProjectId(projectId);
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription());
        entity.setStatus("ACTIVE");

        templateMapper.insert(entity);

        // 创建初始草稿版本 v1
        TemplateVersionEntity version = new TemplateVersionEntity();
        version.setTemplateId(entity.getId());
        version.setVersionNo("v1");
        version.setStatus("DRAFT");
        version.setFieldSchema("[]");
        version.setCategoryIds("[]");
        templateVersionMapper.insert(version);

        entity.setCurrentVersionId(version.getId());
        templateMapper.updateById(entity);

        return toVOWithCurrentVersion(entity);
    }

    /**
     * 模板详情 + 当前版本。
     */
    public TemplateVO getDetail(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateEntity entity = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, id)
                .eq(TemplateEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toVOWithCurrentVersion(entity);
    }

    /**
     * 更新模板名称/描述（已被数据集绑定不可改名）。
     */
    @Transactional
    public TemplateVO update(Long id, TemplateDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateEntity entity = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, id)
                .eq(TemplateEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 唯一性校验
        if (dto.getName() != null && !dto.getName().equals(entity.getName())) {
            boolean exists = templateMapper.exists(Wrappers.<TemplateEntity>lambdaQuery()
                    .eq(TemplateEntity::getProjectId, projectId)
                    .eq(TemplateEntity::getName, dto.getName())
                    .ne(TemplateEntity::getId, id));
            if (exists) {
                throw new BizException(ErrorCode.DUPLICATE_KEY, "模板名已存在");
            }
            // TODO: 检查是否被数据集绑定（dataset.template_version_id 关联当前版本）
            // 暂时允许改名
        }

        if (dto.getName() != null) entity.setName(dto.getName());
        if (dto.getDescription() != null) entity.setDescription(dto.getDescription());

        templateMapper.updateById(entity);
        return toVOWithCurrentVersion(entity);
    }

    /**
     * 归档/恢复模板。
     */
    @Transactional
    public void archive(Long id, boolean archive) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateEntity entity = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, id)
                .eq(TemplateEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // TODO: 检查是否有未完成任务（task 表关联 dataset -> template_version）
        // 暂时跳过

        entity.setStatus(archive ? "ARCHIVED" : "ACTIVE");
        templateMapper.updateById(entity);
    }

    /**
     * 版本历史列表（游标分页）。
     */
    public IPage<TemplateVersionSimpleVO> listVersions(Long templateId, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();
        // 校验模板归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, templateId)
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Page<TemplateVersionEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        IPage<TemplateVersionEntity> result = templateVersionMapper.selectPage(page, Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getTemplateId, templateId)
                .orderByDesc(TemplateVersionEntity::getId));

        return result.convert(this::toSimpleVO);
    }

    /**
     * 导入模板 JSON（生成新模板 + DRAFT 版本）。
     */
    @Transactional
    public TemplateVO importTemplate(TemplateImportDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 解析 templateJson，校验 JSON Schema 结构
        JsonNode json;
        try {
            json = objectMapper.readTree(dto.getTemplateJson());
        } catch (Exception e) {
            throw new BizException(ErrorCode.TEMPLATE_PUBLISH_VALIDATION_FAILED, "模板 JSON 格式错误: " + e.getMessage());
        }

        // 基础字段校验
        if (!json.has("fields") || !json.get("fields").isArray()) {
            throw new BizException(ErrorCode.TEMPLATE_PUBLISH_VALIDATION_FAILED, "模板 JSON 必须包含 fields 数组");
        }

        // 创建新模板
        TemplateEntity entity = new TemplateEntity();
        entity.setProjectId(projectId);
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription() != null ? dto.getDescription() : json.path("description").asText(""));
        entity.setStatus("ACTIVE");
        templateMapper.insert(entity);

        // 创建 DRAFT 版本
        TemplateVersionEntity version = new TemplateVersionEntity();
        version.setTemplateId(entity.getId());
        version.setVersionNo("v1");
        version.setStatus("DRAFT");
        version.setFieldSchema(json.path("fields").toString());
        version.setCategoryIds(json.has("categoryIds") ? json.path("categoryIds").toString() : "[]");
        templateVersionMapper.insert(version);

        // 批量插入字段定义
        ArrayNode fieldsArray = (ArrayNode) json.path("fields");
        int sortOrder = 0;
        for (JsonNode fieldNode : fieldsArray) {
            TemplateFieldEntity field = new TemplateFieldEntity();
            field.setTemplateVersionId(version.getId());
            field.setFieldKey(fieldNode.path("fieldKey").asText());
            field.setFieldLabel(fieldNode.path("fieldLabel").asText());
            field.setFieldType(fieldNode.path("fieldType").asText());
            field.setIsRequired(fieldNode.path("isRequired").asBoolean() ? 1 : 0);
            String validationRule = fieldNode.path("validationRule").asText("");
            field.setValidationRule(validationRule.isBlank() ? null : validationRule);
            if (fieldNode.has("options") && fieldNode.get("options").isArray()) {
                field.setOptions(fieldNode.path("options").toString());
            } else {
                field.setOptions("[]");
            }
            field.setSortOrder(fieldNode.path("sortOrder").asInt(sortOrder++));
            templateFieldMapper.insert(field);
        }

        entity.setCurrentVersionId(version.getId());
        templateMapper.updateById(entity);

        return toVOWithCurrentVersion(entity);
    }

    /**
     * 导出模板 JSON（当前版本 + 字段 + 标签快照）。
     */
    public TemplateExportVO exportTemplate(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateEntity entity = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, id)
                .eq(TemplateEntity::getProjectId, projectId));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 获取当前版本
        TemplateVersionEntity version = templateVersionMapper.selectById(entity.getCurrentVersionId());
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "当前版本不存在");
        }

        // 获取字段定义
        List<TemplateFieldEntity> fields = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, version.getId())
                .orderByAsc(TemplateFieldEntity::getSortOrder, TemplateFieldEntity::getId));

        // 获取标签详情
        List<CategoryVO> categories = List.of();
        if (version.getCategoryIds() != null && !version.getCategoryIds().isBlank()) {
            try {
                List<Long> catIds = objectMapper.readValue(version.getCategoryIds(), objectMapper.getTypeFactory().constructCollectionType(List.class, Long.class));
                if (!catIds.isEmpty()) {
                    List<CategoryVO> catVOs = catIds.stream()
                            .map(catId -> categoryMapper.selectById(catId))
                            .filter(c -> c != null && c.getIsDeleted() == 0)
                            .map(c -> {
                                CategoryVO vo = new CategoryVO();
                                vo.setId(c.getId());
                                vo.setName(c.getName());
                                vo.setColor(c.getColor());
                                return vo;
                            })
                            .toList();
                    categories = catVOs;
                }
            } catch (Exception e) {
                log.warn("解析 categoryIds 失败: versionId={}", version.getId(), e);
            }
        }

        TemplateExportVO vo = new TemplateExportVO();
        vo.setName(entity.getName());
        vo.setDescription(entity.getDescription());
        vo.setVersionNo(version.getVersionNo());
        vo.setVersionStatus(version.getStatus());
        vo.setFields(fields.stream().map(this::toFieldVO).toList());
        vo.setCategories(categories);
        vo.setExportedAt(LocalDateTime.now());
        return vo;
    }

    private TemplateVO toVOWithCurrentVersion(TemplateEntity entity) {
        TemplateVO vo = new TemplateVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setName(entity.getName());
        vo.setDescription(entity.getDescription());
        vo.setCurrentVersionId(entity.getCurrentVersionId());
        vo.setStatus(entity.getStatus());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());

        if (entity.getCurrentVersionId() != null) {
            TemplateVersionEntity version = templateVersionMapper.selectById(entity.getCurrentVersionId());
            if (version != null) {
                vo.setCurrentVersion(toSimpleVO(version));
            }
        }
        return vo;
    }

    private TemplateVersionSimpleVO toSimpleVO(TemplateVersionEntity version) {
        TemplateVersionSimpleVO vo = new TemplateVersionSimpleVO();
        vo.setId(version.getId());
        vo.setVersionNo(version.getVersionNo());
        vo.setStatus(version.getStatus());
        vo.setPublishedAt(version.getPublishedAt());
        return vo;
    }

    private TemplateFieldVO toFieldVO(TemplateFieldEntity entity) {
        TemplateFieldVO vo = new TemplateFieldVO();
        vo.setId(entity.getId());
        vo.setFieldKey(entity.getFieldKey());
        vo.setFieldLabel(entity.getFieldLabel());
        vo.setFieldType(entity.getFieldType());
        vo.setIsRequired(entity.getIsRequired() != null && entity.getIsRequired() == 1);
        vo.setValidationRule(entity.getValidationRule());
        if (entity.getOptions() != null && !entity.getOptions().isBlank()) {
            try {
                vo.setOptions(objectMapper.readValue(entity.getOptions(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, FieldOptionDTO.class)));
            } catch (Exception e) {
                log.warn("反序列化 options 失败: fieldId={}", entity.getId(), e);
                vo.setOptions(List.of());
            }
        } else {
            vo.setOptions(List.of());
        }
        vo.setSortOrder(entity.getSortOrder());
        return vo;
    }
}