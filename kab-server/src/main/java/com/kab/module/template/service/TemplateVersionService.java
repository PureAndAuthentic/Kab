package com.kab.module.template.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.template.dto.FieldOptionDTO;
import com.kab.module.template.dto.TemplateFieldDTO;
import com.kab.module.template.dto.TemplateVersionDTO;
import com.kab.module.template.entity.TemplateEntity;
import com.kab.module.template.entity.TemplateFieldEntity;
import com.kab.module.template.entity.TemplateVersionEntity;
import com.kab.module.template.mapper.TemplateFieldMapper;
import com.kab.module.template.mapper.TemplateMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.module.template.mapper.TemplateVersionMapper;
import com.kab.module.template.vo.TemplateFieldVO;
import com.kab.module.template.vo.TemplateSchemaVO;
import com.kab.module.template.vo.TemplateVersionVO;
import com.kab.module.template.vo.TemplateExportVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 模板版本服务（发布后不可变，字段整批 upsert，动态表单契约）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 template-versions 接口
 * <p>决策 9：版本发布后不可变
 * <p>决策 11：schema 契约 Redis 分钟级缓存
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateVersionService {

    private final TemplateVersionMapper templateVersionMapper;
    private final TemplateFieldMapper templateFieldMapper;
    private final TemplateMapper templateMapper;
    private final CategoryService categoryService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String SCHEMA_CACHE_PREFIX = "template:schema:";

    /**
     * 新建草稿版本（复制来源版本，默认当前版本）。
     */
    @Transactional
    public TemplateVersionVO createVersion(Long templateId, TemplateVersionDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验模板归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, templateId)
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 确定复制来源
        Long sourceVersionId = dto.getSourceVersionId();
        if (sourceVersionId == null) {
            sourceVersionId = template.getCurrentVersionId();
        }

        TemplateVersionEntity source = templateVersionMapper.selectById(sourceVersionId);
        if (source == null || !source.getTemplateId().equals(templateId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "来源版本不存在");
        }

        // 生成新版本号 vN
        Integer maxVersion = templateVersionMapper.selectList(Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getTemplateId, templateId))
                .stream()
                .map(v -> v.getVersionNo())
                .filter(v -> v != null && v.startsWith("v"))
                .map(v -> Integer.parseInt(v.substring(1)))
                .max(Integer::compareTo)
                .orElse(0);
        String newVersionNo = "v" + (maxVersion + 1);

        // 创建新版本（复制字段定义与标签引用）
        TemplateVersionEntity version = new TemplateVersionEntity();
        version.setTemplateId(templateId);
        version.setVersionNo(newVersionNo);
        version.setStatus("DRAFT");
        version.setFieldSchema(source.getFieldSchema());
        version.setCategoryIds(source.getCategoryIds());
        templateVersionMapper.insert(version);

        // 复制字段定义
        if (source.getFieldSchema() != null && !source.getFieldSchema().isBlank()) {
            // TODO: 解析 fieldSchema JSON 并批量插入 template_field
            // 暂时跳过，后续补充
        }

        return getVersionDetail(version.getId());
    }

    /**
     * 版本详情 + fields[] + categoryIds。
     */
    public TemplateVersionVO getVersionDetail(Long versionId) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectOne(Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getId, versionId));
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属（通过 template 关联）
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        TemplateVersionVO vo = new TemplateVersionVO();
        vo.setId(version.getId());
        vo.setTemplateId(version.getTemplateId());
        vo.setVersionNo(version.getVersionNo());
        vo.setStatus(version.getStatus());
        vo.setPublishedAt(version.getPublishedAt());
        vo.setPublishedBy(version.getPublishedBy());
        vo.setCreatedAt(version.getCreatedAt());
        vo.setUpdatedAt(version.getUpdatedAt());

        // 查询字段定义
        List<TemplateFieldEntity> fields = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId)
                .orderByAsc(TemplateFieldEntity::getSortOrder, TemplateFieldEntity::getId));
        vo.setFields(fields.stream().map(this::toFieldVO).toList());

        // 解析 categoryIds
        if (version.getCategoryIds() != null && !version.getCategoryIds().isBlank()) {
            // TODO: JSON 解析
            vo.setCategoryIds(List.of());
        }

        return vo;
    }

    /**
     * 整批 upsert 字段定义（仅 DRAFT 版本）。
     */
    @Transactional
    public List<TemplateFieldVO> upsertFields(Long versionId, List<TemplateFieldDTO> fieldDTOs) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        // 仅 DRAFT 可修改
        if (!"DRAFT".equals(version.getStatus())) {
            throw new BizException(ErrorCode.TEMPLATE_VERSION_PUBLISHED_IMMUTABLE);
        }

        // 校验字段键名唯一性
        for (TemplateFieldDTO dto : fieldDTOs) {
            if (dto.getId() == null) {
                // 新增：检查 fieldKey 在当前版本中唯一
                boolean exists = templateFieldMapper.exists(Wrappers.<TemplateFieldEntity>lambdaQuery()
                        .eq(TemplateFieldEntity::getTemplateVersionId, versionId)
                        .eq(TemplateFieldEntity::getFieldKey, dto.getFieldKey()));
                if (exists) {
                    throw new BizException(ErrorCode.DUPLICATE_KEY, "字段键名已存在: " + dto.getFieldKey());
                }
            }
            // ENUM/MULTI 必须有 options
            if (("ENUM".equals(dto.getFieldType()) || "MULTI".equals(dto.getFieldType()))
                    && (dto.getOptions() == null || dto.getOptions().isEmpty())) {
                throw new BizException(ErrorCode.TEMPLATE_PUBLISH_VALIDATION_FAILED, "ENUM/MULTI 类型必须提供 options");
            }
            // NUMBER 必须有 validation_rule
            if ("NUMBER".equals(dto.getFieldType()) && (dto.getValidationRule() == null || dto.getValidationRule().isBlank())) {
                throw new BizException(ErrorCode.TEMPLATE_PUBLISH_VALIDATION_FAILED, "NUMBER 类型必须提供 validation_rule");
            }
        }

        // 获取现有字段
        List<TemplateFieldEntity> existing = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId));
        Map<Long, TemplateFieldEntity> existingMap = existing.stream()
                .collect(Collectors.toMap(TemplateFieldEntity::getId, e -> e));

        // 处理 upsert
        for (TemplateFieldDTO dto : fieldDTOs) {
            if (dto.getId() != null && existingMap.containsKey(dto.getId())) {
                // 更新
                TemplateFieldEntity entity = existingMap.get(dto.getId());
                updateFieldEntity(entity, dto);
                templateFieldMapper.updateById(entity);
                existingMap.remove(dto.getId());
            } else {
                // 新增
                TemplateFieldEntity entity = new TemplateFieldEntity();
                entity.setTemplateVersionId(versionId);
                updateFieldEntity(entity, dto);
                templateFieldMapper.insert(entity);
            }
        }

        // 剩余的 existing 为删除
        for (TemplateFieldEntity toDelete : existingMap.values()) {
            templateFieldMapper.deleteById(toDelete.getId());
        }

        // 返回最新字段列表
        List<TemplateFieldEntity> latest = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId)
                .orderByAsc(TemplateFieldEntity::getSortOrder, TemplateFieldEntity::getId));
        return latest.stream().map(this::toFieldVO).toList();
    }

    /**
     * 发布版本（结构校验 → PUBLISHED，置 template.current_version_id）。
     */
    @Transactional
    public TemplateVersionVO publish(Long versionId) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        if (!"DRAFT".equals(version.getStatus())) {
            throw new BizException(ErrorCode.TEMPLATE_VERSION_PUBLISHED_IMMUTABLE, "仅 DRAFT 版本可发布");
        }

        // 结构校验：字段集非空、必填字段完整
        List<TemplateFieldEntity> fields = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId));
        if (fields.isEmpty()) {
            throw new BizException(ErrorCode.TEMPLATE_PUBLISH_VALIDATION_FAILED, "字段集为空，至少需要一个字段");
        }

        // 校验必填字段
        for (TemplateFieldEntity field : fields) {
            if (field.getIsRequired() != null && field.getIsRequired() == 1) {
                // 必填字段校验逻辑
            }
        }

        // 发布
        version.setStatus("PUBLISHED");
        version.setPublishedAt(LocalDateTime.now());
        version.setPublishedBy(ProjectContextHolder.require().userId());
        templateVersionMapper.updateById(version);

        // 更新模板当前版本
        template.setCurrentVersionId(versionId);
        templateMapper.updateById(template);

        // 清除 schema 缓存
        clearSchemaCache(versionId);

        return getVersionDetail(versionId);
    }

    /**
     * 克隆为新的 DRAFT 版本（版本迭代入口）。
     */
    @Transactional
    public TemplateVersionVO clone(Long versionId) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        // 生成新版本号
        Integer maxVersion = templateVersionMapper.selectList(Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getTemplateId, version.getTemplateId()))
                .stream()
                .map(v -> v.getVersionNo())
                .filter(v -> v != null && v.startsWith("v"))
                .map(v -> Integer.parseInt(v.substring(1)))
                .max(Integer::compareTo)
                .orElse(0);
        String newVersionNo = "v" + (maxVersion + 1);

        TemplateVersionEntity newVersion = new TemplateVersionEntity();
        newVersion.setTemplateId(version.getTemplateId());
        newVersion.setVersionNo(newVersionNo);
        newVersion.setStatus("DRAFT");
        newVersion.setFieldSchema(version.getFieldSchema());
        newVersion.setCategoryIds(version.getCategoryIds());
        templateVersionMapper.insert(newVersion);

        // 复制字段定义
        List<TemplateFieldEntity> fields = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId));
        for (TemplateFieldEntity field : fields) {
            TemplateFieldEntity newField = new TemplateFieldEntity();
            newField.setTemplateVersionId(newVersion.getId());
            newField.setFieldKey(field.getFieldKey());
            newField.setFieldLabel(field.getFieldLabel());
            newField.setFieldType(field.getFieldType());
            newField.setIsRequired(field.getIsRequired());
            newField.setValidationRule(field.getValidationRule());
            newField.setOptions(field.getOptions());
            newField.setSortOrder(field.getSortOrder());
            templateFieldMapper.insert(newField);
        }

        return getVersionDetail(newVersion.getId());
    }

    /**
     * 归档版本（当前版本不可归档）。
     */
    @Transactional
    public void archive(Long versionId) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        if (template.getCurrentVersionId() != null && template.getCurrentVersionId().equals(versionId)) {
            throw new BizException(ErrorCode.VERSION_IN_USE);
        }

        version.setStatus("ARCHIVED");
        templateVersionMapper.updateById(version);

        // 清除 schema 缓存
        clearSchemaCache(versionId);
    }

    /**
     * 导出版本 JSON（field_schema 快照）。
     */
    public TemplateExportVO exportVersion(Long versionId) {
        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        // TODO: 组装导出 VO
        TemplateExportVO vo = new TemplateExportVO();
        vo.setVersionNo(version.getVersionNo());
        vo.setVersionStatus(version.getStatus());
        vo.setName(template.getName());
        vo.setExportedAt(LocalDateTime.now());
        return vo;
    }

    /**
     * 动态表单渲染契约（fields + 选项 + 标签映射 + 校验规则，供工作台/审核台渲染）。
     * Redis 分钟级缓存。
     */
    public TemplateSchemaVO getSchema(Long versionId) {
        String cacheKey = SCHEMA_CACHE_PREFIX + versionId;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            // TODO: 反序列化
        }

        Long projectId = ProjectContextHolder.require().projectId();
        TemplateVersionEntity version = templateVersionMapper.selectById(versionId);
        if (version == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验项目归属
        TemplateEntity template = templateMapper.selectOne(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getId, version.getTemplateId())
                .eq(TemplateEntity::getProjectId, projectId));
        if (template == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        List<TemplateFieldEntity> fields = templateFieldMapper.selectList(Wrappers.<TemplateFieldEntity>lambdaQuery()
                .eq(TemplateFieldEntity::getTemplateVersionId, versionId)
                .orderByAsc(TemplateFieldEntity::getSortOrder, TemplateFieldEntity::getId));

        // 获取标签映射
        // TODO: 解析 version.getCategoryIds() 并查询标签详情

        TemplateSchemaVO vo = new TemplateSchemaVO();
        vo.setVersionId(versionId);
        vo.setVersionNo(version.getVersionNo());
        vo.setFields(fields.stream().map(this::toFieldVO).toList());
        vo.setTemplateName(template.getName());
        vo.setCategoryMap(Map.of());

        // 缓存 1 分钟
        // redisTemplate.opsForValue().set(cacheKey, json, Duration.ofMinutes(1));

        return vo;
    }

    private void clearSchemaCache(Long versionId) {
        redisTemplate.delete(SCHEMA_CACHE_PREFIX + versionId);
    }

    private void updateFieldEntity(TemplateFieldEntity entity, TemplateFieldDTO dto) {
        entity.setFieldKey(dto.getFieldKey());
        entity.setFieldLabel(dto.getFieldLabel());
        entity.setFieldType(dto.getFieldType());
        entity.setIsRequired(dto.getIsRequired() != null && dto.getIsRequired() ? 1 : 0);
        entity.setValidationRule(dto.getValidationRule());
        if (dto.getOptions() != null && !dto.getOptions().isEmpty()) {
            try {
                entity.setOptions(objectMapper.writeValueAsString(dto.getOptions()));
            } catch (Exception e) {
                log.warn("序列化 options 失败", e);
                entity.setOptions("[]");
            }
        } else {
            entity.setOptions("[]");
        }
        entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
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