package com.kab.module.dataset.controller;

import com.kab.common.context.ProjectContextHolder;
import com.kab.module.dataset.service.SceneGroupService;
import com.kab.module.dataset.vo.SceneGroupVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 场景组控制器（同步接口）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets/{id}/scenes/sync 接口
 * <p>列表接口在 DatasetController 中定义
 */
@Tag(name = "SceneGroups", description = "场景组管理（防泄漏分组）")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SceneGroupController {

    private final SceneGroupService sceneGroupService;

    /**
     * 同步场景组（从 Episode 的 scene_id 自动聚合生成/更新）。
     *
     * <p>导入管道完成后调用，按 Episode 的 scene_id 聚合生成场景组。
     */
    @Operation(summary = "同步场景组")
    @PostMapping("/datasets/{id}/scenes/sync")
    public List<SceneGroupVO> sync(@Parameter(description = "数据集 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return sceneGroupService.sync(id);
    }
}