package com.kab.module.dataset.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.kab.common.api.PageResult;
import com.kab.common.context.ProjectContextHolder;
import com.kab.module.dataset.dto.SplitDTO;
import com.kab.module.dataset.service.SplitService;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.SplitVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 切分控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 splits 接口
 */
@Tag(name = "Splits", description = "切分管理（防泄漏按 scene_id 分组）")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SplitController {

    private final SplitService splitService;

    /**
     * 切分列表（TRAIN/VAL/TEST + 比例/数量）。
     */
    @Operation(summary = "切分列表")
    @GetMapping("/datasets/{id}/splits")
    public PageResult<SplitVO> list(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<SplitVO> page = splitService.list(id, cursor, limit);
        List<SplitVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }

    /**
     * 生成/重新生成切分（按 scene_id 分组防泄漏）。
     */
    @Operation(summary = "生成/重新生成切分")
    @PostMapping("/datasets/{id}/splits")
    public List<SplitVO> generate(
            @Parameter(description = "数据集 ID") @PathVariable Long id,
            @Validated @RequestBody SplitDTO dto) {
        ProjectContextHolder.require();
        return splitService.generate(id, dto);
    }

    /**
     * 切分内 Episode 列表。
     */
    @Operation(summary = "切分内 Episode 列表")
    @GetMapping("/splits/{id}/episodes")
    public PageResult<EpisodeVO> listSplitEpisodes(
            @Parameter(description = "切分 ID") @PathVariable Long id,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        IPage<EpisodeVO> page = splitService.listSplitEpisodes(id, cursor, limit);
        List<EpisodeVO> records = page.getRecords();
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return PageResult.of(records, nextCursor);
    }
}