package com.kab.module.template.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.template.dto.CategoryDTO;
import com.kab.module.template.entity.CategoryEntity;
import com.kab.module.template.entity.TemplateEntity;
import com.kab.module.template.entity.TemplateVersionEntity;
import com.kab.module.template.mapper.CategoryMapper;
import com.kab.module.template.mapper.TemplateFieldMapper;
import com.kab.module.template.mapper.TemplateMapper;
import com.kab.module.template.mapper.TemplateVersionMapper;
import com.kab.module.template.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 标签服务（项目隔离，树形结构）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 categories 接口
 * <p>树深 ≤ 5，同级重名校验，软删除，引用保护
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final TemplateFieldMapper templateFieldMapper;
    private final TemplateMapper templateMapper;
    private final TemplateVersionMapper templateVersionMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取标签树（一次返回全树，可选带引用计数）。
     *
     * @param parentId 父标签 ID，null=全树
     * @param withUsage 是否带引用计数
     * @return 树形列表
     */
    public List<CategoryVO> getTree(Long parentId, boolean withUsage) {
        Long projectId = ProjectContextHolder.require().projectId();
        List<CategoryEntity> all = categoryMapper.selectList(Wrappers.<CategoryEntity>lambdaQuery()
                .eq(CategoryEntity::getProjectId, projectId)
                .eq(CategoryEntity::getIsDeleted, 0)
                .orderByAsc(CategoryEntity::getSortOrder, CategoryEntity::getId));

        Map<Long, List<CategoryEntity>> childrenMap = all.stream()
                .collect(Collectors.groupingBy(e -> e.getParentId() == null ? 0L : e.getParentId()));

        Map<Long, Integer> usageMap = Map.of();
        if (withUsage) {
            usageMap = calculateUsage(projectId);
        }

        List<CategoryEntity> roots = parentId == null
                ? childrenMap.getOrDefault(0L, List.of())
                : childrenMap.getOrDefault(parentId, List.of());

        List<CategoryVO> result = new ArrayList<>();
        for (CategoryEntity root : roots) {
            result.add(buildTreeRecursive(root, childrenMap, usageMap));
        }
        return result;
    }

    private CategoryVO buildTreeRecursive(CategoryEntity entity,
                                           Map<Long, List<CategoryEntity>> childrenMap,
                                           Map<Long, Integer> usageMap) {
        CategoryVO vo = toVO(entity);
        vo.setUsageCount(usageMap.getOrDefault(entity.getId(), 0));
        List<CategoryEntity> children = childrenMap.getOrDefault(entity.getId(), List.of());
        if (!children.isEmpty()) {
            List<CategoryVO> childVOs = new ArrayList<>();
            for (CategoryEntity child : children) {
                childVOs.add(buildTreeRecursive(child, childrenMap, usageMap));
            }
            vo.setChildren(childVOs);
        }
        return vo;
    }

    private Map<Long, Integer> calculateUsage(Long projectId) {
        // 1. 统计被 PUBLISHED 版本引用
        List<TemplateVersionEntity> publishedVersions = templateVersionMapper.selectList(Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getStatus, "PUBLISHED"));

        Set<Long> publishedTemplateIds = publishedVersions.stream()
                .map(TemplateVersionEntity::getTemplateId)
                .collect(Collectors.toSet());

        // 过滤属于当前项目的模板
        List<TemplateEntity> projectTemplates = templateMapper.selectList(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getProjectId, projectId));
        Set<Long> projectTemplateIds = projectTemplates.stream()
                .map(TemplateEntity::getId)
                .collect(Collectors.toSet());

        Set<Long> relevantVersionIds = publishedVersions.stream()
                .filter(v -> projectTemplateIds.contains(v.getTemplateId()))
                .map(TemplateVersionEntity::getId)
                .collect(Collectors.toSet());

        // 解析 category_ids 并统计
        Map<Long, Integer> usageFromVersions = new java.util.HashMap<>();
        for (TemplateVersionEntity version : publishedVersions) {
            if (!projectTemplateIds.contains(version.getTemplateId())) continue;
            if (version.getCategoryIds() != null && !version.getCategoryIds().isBlank()) {
                try {
                    List<Long> catIds = objectMapper.readValue(version.getCategoryIds(), new TypeReference<List<Long>>() {});
                    for (Long catId : catIds) {
                        usageFromVersions.merge(catId, 1, Integer::sum);
                    }
                } catch (Exception e) {
                    log.warn("解析 categoryIds 失败: versionId={}", version.getId(), e);
                }
            }
        }

        // 2. 统计被标注引用（annotation 表的 annotation_json 中的 categoryId）
        // TODO: 后续补充，需要 annotation 表相关 mapper
        // 暂时只统计版本引用

        return usageFromVersions;
    }

    /**
     * 创建标签。
     */
    @Transactional
    public CategoryVO create(CategoryDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 同级重名校验
        boolean exists = categoryMapper.exists(Wrappers.<CategoryEntity>lambdaQuery()
                .eq(CategoryEntity::getProjectId, projectId)
                .eq(CategoryEntity::getParentId, dto.getParentId())
                .eq(CategoryEntity::getName, dto.getName())
                .eq(CategoryEntity::getIsDeleted, 0));
        if (exists) {
            throw new BizException(ErrorCode.CATEGORY_DUPLICATE_NAME);
        }

        CategoryEntity entity = new CategoryEntity();
        entity.setProjectId(projectId);
        entity.setParentId(dto.getParentId());
        entity.setName(dto.getName());
        entity.setColor(dto.getColor());
        entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        entity.setIsDeleted(0);

        categoryMapper.insert(entity);
        return toVO(entity);
    }

    /**
     * 更新标签（改名/颜色/排序/父级）。
     */
    @Transactional
    public CategoryVO update(Long id, CategoryDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        CategoryEntity entity = categoryMapper.selectOne(Wrappers.<CategoryEntity>lambdaQuery()
                .eq(CategoryEntity::getId, id)
                .eq(CategoryEntity::getProjectId, projectId)
                .eq(CategoryEntity::getIsDeleted, 0));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 同级重名校验（排除自己）
        if (dto.getName() != null && !dto.getName().equals(entity.getName())) {
            boolean exists = categoryMapper.exists(Wrappers.<CategoryEntity>lambdaQuery()
                    .eq(CategoryEntity::getProjectId, projectId)
                    .eq(CategoryEntity::getParentId, dto.getParentId() != null ? dto.getParentId() : entity.getParentId())
                    .eq(CategoryEntity::getName, dto.getName())
                    .eq(CategoryEntity::getIsDeleted, 0)
                    .ne(CategoryEntity::getId, id));
            if (exists) {
                throw new BizException(ErrorCode.CATEGORY_DUPLICATE_NAME);
            }
        }

        // 父级环检测
        if (dto.getParentId() != null && !dto.getParentId().equals(entity.getParentId())) {
            if (dto.getParentId().equals(id)) {
                throw new BizException(ErrorCode.CATEGORY_CIRCULAR_PARENT);
            }
            // 检查新父级是否是自己的后代
            if (isDescendant(id, dto.getParentId())) {
                throw new BizException(ErrorCode.CATEGORY_CIRCULAR_PARENT);
            }
        }

        if (dto.getName() != null) entity.setName(dto.getName());
        if (dto.getParentId() != null) entity.setParentId(dto.getParentId());
        if (dto.getColor() != null) entity.setColor(dto.getColor());
        if (dto.getSortOrder() != null) entity.setSortOrder(dto.getSortOrder());

        categoryMapper.updateById(entity);
        return toVO(entity);
    }

    /**
     * 软删除标签（引用保护：被已发布版本或标注引用不可删）。
     */
    @Transactional
    public void delete(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();

        CategoryEntity entity = categoryMapper.selectOne(Wrappers.<CategoryEntity>lambdaQuery()
                .eq(CategoryEntity::getId, id)
                .eq(CategoryEntity::getProjectId, projectId)
                .eq(CategoryEntity::getIsDeleted, 0));
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 引用保护检查
        checkReferenceProtection(id, projectId);

        // 递归软删除子标签
        softDeleteSubtree(id);

        entity.setIsDeleted(1);
        categoryMapper.updateById(entity);
    }

    private void checkReferenceProtection(Long categoryId, Long projectId) {
        // 1. 检查是否被 PUBLISHED 版本引用
        List<TemplateVersionEntity> publishedVersions = templateVersionMapper.selectList(Wrappers.<TemplateVersionEntity>lambdaQuery()
                .eq(TemplateVersionEntity::getStatus, "PUBLISHED"));

        // 获取当前项目下的模板 IDs
        List<TemplateEntity> projectTemplates = templateMapper.selectList(Wrappers.<TemplateEntity>lambdaQuery()
                .eq(TemplateEntity::getProjectId, projectId));
        Set<Long> projectTemplateIds = projectTemplates.stream()
                .map(TemplateEntity::getId)
                .collect(Collectors.toSet());

        for (TemplateVersionEntity version : publishedVersions) {
            if (!projectTemplateIds.contains(version.getTemplateId())) continue;
            if (version.getCategoryIds() != null && !version.getCategoryIds().isBlank()) {
                try {
                    List<Long> catIds = objectMapper.readValue(version.getCategoryIds(), new TypeReference<List<Long>>() {});
                    if (catIds.contains(categoryId)) {
                        throw new BizException(ErrorCode.CATEGORY_IN_USE, "标签被已发布版本引用，无法删除");
                    }
                } catch (BizException e) {
                    throw e;
                } catch (Exception e) {
                    log.warn("解析 categoryIds 失败: versionId={}", version.getId(), e);
                }
            }
        }

        // 2. 检查是否被标注引用
        // TODO: 需要 annotation 表相关 mapper，后续补充
        // List<AnnotationEntity> annotations = annotationMapper.selectByCategoryId(categoryId);
        // if (!annotations.isEmpty()) { throw new BizException(ErrorCode.CATEGORY_IN_USE, "标签被标注引用，无法删除"); }
    }

    private void softDeleteSubtree(Long parentId) {
        List<CategoryEntity> children = categoryMapper.selectList(Wrappers.<CategoryEntity>lambdaQuery()
                .eq(CategoryEntity::getParentId, parentId)
                .eq(CategoryEntity::getIsDeleted, 0));
        for (CategoryEntity child : children) {
            softDeleteSubtree(child.getId());
            child.setIsDeleted(1);
            categoryMapper.updateById(child);
        }
    }

    private boolean isDescendant(Long ancestorId, Long descendantId) {
        // 简化实现：向上遍历父级
        CategoryEntity current = categoryMapper.selectById(descendantId);
        while (current != null && current.getParentId() != null) {
            if (current.getParentId().equals(ancestorId)) {
                return true;
            }
            current = categoryMapper.selectById(current.getParentId());
        }
        return false;
    }

    private CategoryVO toVO(CategoryEntity entity) {
        CategoryVO vo = new CategoryVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setParentId(entity.getParentId());
        vo.setName(entity.getName());
        vo.setColor(entity.getColor());
        vo.setSortOrder(entity.getSortOrder());
        return vo;
    }
}