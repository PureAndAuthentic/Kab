package com.kab.module.dataset.controller;

import com.kab.common.api.PageResult;
import com.kab.common.context.ProjectContextHolder;
import com.kab.module.dataset.dto.PresignBatchDTO;
import com.kab.module.dataset.dto.PresignBatchVO;
import com.kab.module.dataset.service.EpisodeService;
import com.kab.module.dataset.vo.ChannelVO;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.FrameLocateVO;
import com.kab.module.dataset.vo.FrameMapVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Episode/通道/帧/预签名控制器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/channels/frames/presign 接口
 */
@Tag(name = "Episodes", description = "Episode 详情、通道、时间轴映射、媒体预签名")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EpisodeController {

    private final EpisodeService episodeService;

    /**
     * Episode 详情（元数据 + calibration 版本 + channels 概要）。
     */
    @Operation(summary = "Episode 详情")
    @GetMapping("/episodes/{id}")
    public EpisodeVO getEpisode(@Parameter(description = "Episode ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return episodeService.getDetail(id);
    }

    /**
     * 通道列表。
     */
    @Operation(summary = "通道列表")
    @GetMapping("/episodes/{id}/channels")
    public List<ChannelVO> listChannels(@Parameter(description = "Episode ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return episodeService.listChannels(id);
    }

    /**
     * 通道详情。
     */
    @Operation(summary = "通道详情")
    @GetMapping("/channels/{id}")
    public ChannelVO getChannel(@Parameter(description = "通道 ID") @PathVariable Long id) {
        ProjectContextHolder.require();
        return episodeService.getChannel(id);
    }

    /**
     * frame_map 时间轴查询（游标分页，排序 frame_index ASC，跨度 ≤ 10000 帧）。
     */
    @Operation(summary = "时间轴映射查询")
    @GetMapping("/episodes/{id}/frames")
    public FrameMapVO queryFrames(
            @Parameter(description = "Episode ID") @PathVariable Long id,
            @Parameter(description = "通道 ID 筛选") @RequestParam(required = false) Long channelId,
            @Parameter(description = "起始帧索引") @RequestParam(required = false) Integer from,
            @Parameter(description = "结束帧索引") @RequestParam(required = false) Integer to,
            @Parameter(description = "游标（frame_index）") @RequestParam(required = false) String cursor,
            @Parameter(description = "每页大小，最大 100") @RequestParam(required = false) Integer limit) {
        ProjectContextHolder.require();
        return episodeService.queryFrames(id, channelId, from, to, cursor, limit);
    }

    /**
     * 时间戳定位帧索引（工作台 Seek）。
     */
    @Operation(summary = "时间戳定位帧索引")
    @GetMapping("/episodes/{id}/frames/locate")
    public FrameLocateVO locateFrames(
            @Parameter(description = "Episode ID") @PathVariable Long id,
            @Parameter(description = "目标时间戳（微秒）") @RequestParam Long timestampUs,
            @Parameter(description = "通道 ID 列表，不传=所有通道") @RequestParam(required = false) List<Long> channelIds) {
        ProjectContextHolder.require();
        return episodeService.locateFrames(id, timestampUs, channelIds);
    }

    /**
     * 媒体批量预签名（工作台启动一次取齐）。
     */
    @Operation(summary = "媒体批量预签名")
    @PostMapping("/episodes/{id}/presign-batch")
    public PresignBatchVO presignBatch(
            @Parameter(description = "Episode ID") @PathVariable Long id,
            @Validated @RequestBody PresignBatchDTO dto) {
        ProjectContextHolder.require();
        return episodeService.presignBatch(id, dto);
    }

    /**
     * 单通道预签名（分片/LOD 按需）。
     */
    @Operation(summary = "单通道预签名")
    @GetMapping("/channels/{id}/presign")
    public PresignBatchVO.PresignItemVO presignChannel(
            @Parameter(description = "通道 ID") @PathVariable Long id,
            @Parameter(description = "用途 VIDEO_RANGE/POINTCLOUD_LOD/RAW") @RequestParam String purpose,
            @Parameter(description = "起始秒数（VIDEO_RANGE）") @RequestParam(required = false) Integer fromSec,
            @Parameter(description = "结束秒数（VIDEO_RANGE）") @RequestParam(required = false) Integer toSec,
            @Parameter(description = "LOD 级别（POINTCLOUD_LOD）") @RequestParam(required = false) Integer lodLevel) {
        ProjectContextHolder.require();
        return episodeService.presignChannel(id, purpose, fromSec, toSec, lodLevel);
    }
}