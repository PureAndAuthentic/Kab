package com.kab.module.dataset.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.kab.common.api.PageResult;
import com.kab.common.context.ProjectContextHolder;
import com.kab.module.dataset.dto.DatasetDTO;
import com.kab.module.dataset.service.DatasetService;
import com.kab.module.dataset.vo.DatasetVO;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.ObjectBrowserVO;
import com.kab.module.dataset.vo.SceneGroupVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

/**
 * 数据集管理控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets 接口
 */
@Tag(name = "Datasets", description = "数据集管理")
@RestController
@RequestMapping("/api/v1/datasets")
@RequiredArgsConstructor
public class DatasetController {

    private final DatasetService datasetService;

    /**
     * 数据集列表（含 episodeCount/frameCount 统计卡数据）。
     */
    @Operation(summary = "数据集列表")
    @GetMapping
    public PageResult<DatasetVO> list(
            @Parameter(description = "状态筛选 CREATING/IMPORTING/READY/ARCHIVED") @RequestParam(required = false) String status,
            @Parameter(description = "关键字模糊搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<DatasetVO> page = datasetService.list(status, keyword, cursor, limit);
        List<DatasetVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 创建数据集（绑定 PUBLISHED 模板版本）。
     */
    @Operation(summary = "创建数据集")
    @PostMapping
    public DatasetVO create(@Validated @RequestBody DatasetDTO dto) {
        ProjectContextHolder.require();
        return datasetService.create(dto);
    }

    /**
     * 数据集详情 + 统计（episode/frame/scene 计数、split 分布、导入任务状态）。
     */
    @Operation(summary = "数据集详情")
    @GetMapping("/{id}")
    public DatasetVO getDetail(@Parameter(description = "数据集 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return datasetService.getDetail(id);
    }

    /**
     * 更新数据集元数据（仅 CREATING 状态可改）。
     */
    @Operation(summary = "更新数据集")
    @PutMapping("/{id}")
    public DatasetVO update(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Validated @RequestBody DatasetDTO dto) {
        ProjectContextHolder.require();
        return datasetService.update(id, dto);
    }

    /**
     * 归档数据集（有非终态任务不可归档）。
     */
    @Operation(summary = "归档数据集")
    @PatchMapping("/{id}")
    public void archive(@Parameter(description = "数据集 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        datasetService.archive(id);
    }

    /**
     * Episode 列表（游标分页，排序 created_at ASC, id ASC）。
     */
    @Operation(summary = "Episode 列表")
    @GetMapping("/{id}/episodes")
    public PageResult<EpisodeVO> listEpisodes(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "状态筛选 PENDING/READY/FAILED") @RequestParam(required = false) String status,
            @Parameter(description = "场景 ID 筛选") @RequestParam(required = false) String sceneId,
            @Parameter(description = "外部 ID 关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<EpisodeVO> page = datasetService.listEpisodes(id, status, sceneId, keyword, cursor, limit);
        List<EpisodeVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 重试失败 Episode。
     */
    @Operation(summary = "重试失败 Episode")
    @PostMapping("/{id}/episodes/{episodeId}/retry")
    public void retryEpisode(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "Episode ID") @PathVariable Long episodeId) {
        ProjectContextHolder.require();
        datasetService.retryEpisode(id, episodeId);
    }

    /**
     * 场景组列表（游标分页，防泄漏分组）。
     */
    @Operation(summary = "场景组列表")
    @GetMapping("/{id}/scenes")
    public PageResult<SceneGroupVO> listScenes(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<SceneGroupVO> page = datasetService.listScenes(id, cursor, limit);
        List<SceneGroupVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 对象存储浏览器（S3 ListObjectsV2）。
     */
    @Operation(summary = "对象存储浏览器")
    @GetMapping("/{id}/objects")
    public ObjectBrowserVO listObjects(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "前缀") @RequestParam(required = false) String prefix,
            @Parameter(description = "游标") @RequestParam(required = false) String cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        // TODO: 实现对象存储浏览（对接 MinIO/RustFS S3 ListObjectsV2）
        ObjectBrowserVO vo = new ObjectBrowserVO();
        vo.setItems(Collections.emptyList());
        vo.setNextCursor(null);
        vo.setHasMore(false);
        return vo;
    }
}