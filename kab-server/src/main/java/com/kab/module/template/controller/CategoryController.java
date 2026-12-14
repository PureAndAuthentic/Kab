package com.kab.module.template.controller;

import com.kab.common.context.ProjectContextHolder;
import com.kab.common.api.PageResult;
import com.kab.module.template.dto.CategoryDTO;
import com.kab.module.template.service.CategoryService;
import com.kab.module.template.vo.CategoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 标签管理控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.3 categories 接口
 */
@Tag(name = "Categories", description = "标签管理（树形结构，项目隔离）")
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /**
     * 获取标签树。
     */
    @Operation(summary = "获取标签树")
    @GetMapping
    public List<CategoryVO> getTree(
            @Parameter(description = "父标签 ID，不传=全树") @RequestParam(required = false) Long parentId,
            @Parameter(description = "是否包含引用计数") @RequestParam(defaultValue = "false") boolean withUsage) {
        ProjectContextHolder.require(); // 校验项目上下文
        return categoryService.getTree(parentId, withUsage);
    }

    /**
     * 创建标签。
     */
    @Operation(summary = "创建标签")
    @PostMapping
    public CategoryVO create(@Validated @RequestBody CategoryDTO dto) {
        ProjectContextHolder.require();
        return categoryService.create(dto);
    }

    /**
     * 更新标签。
     */
    @Operation(summary = "更新标签")
    @PutMapping("/{id}")
    public CategoryVO update(
            @Parameter(description = "标签 ID") @PathVariable Long id,
            @Validated @RequestBody CategoryDTO dto) {
        ProjectContextHolder.require();
        return categoryService.update(id, dto);
    }

    /**
     * 软删除标签（含子树，引用保护）。
     */
    @Operation(summary = "删除标签")
    @DeleteMapping("/{id}")
    public void delete(@Parameter(description = "标签 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        categoryService.delete(id);
    }
}