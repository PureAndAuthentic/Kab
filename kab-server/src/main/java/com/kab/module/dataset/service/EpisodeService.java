package com.kab.module.dataset.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.module.dataset.dto.PresignBatchDTO;
import com.kab.module.dataset.dto.PresignBatchVO;
import com.kab.module.dataset.entity.ChannelEntity;
import com.kab.module.dataset.entity.EpisodeEntity;
import com.kab.module.dataset.entity.FrameMapEntity;
import com.kab.module.dataset.mapper.ChannelMapper;
import com.kab.module.dataset.mapper.EpisodeMapper;
import com.kab.module.dataset.mapper.FrameMapMapper;
import com.kab.module.dataset.vo.ChannelVO;
import com.kab.module.dataset.vo.EpisodeVO;
import com.kab.module.dataset.vo.FrameLocateVO;
import com.kab.module.dataset.vo.FrameMapVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Episode 服务（含通道、时间轴映射、预签名）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 episodes/channels/frames/presign 接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EpisodeService {

    private final EpisodeMapper episodeMapper;
    private final ChannelMapper channelMapper;
    private final FrameMapMapper frameMapMapper;

    /**
     * Episode 详情（元数据 + calibration 版本 + channels 概要）。
     */
    public EpisodeVO getDetail(Long episodeId) {
        Long projectId = ProjectContextHolder.require().projectId();
        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getProjectId, projectId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toEpisodeDetailVO(episode);
    }

    /**
     * 通道列表。
     */
    public List<ChannelVO> listChannels(Long episodeId) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验 Episode 归属
        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getProjectId, projectId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        List<ChannelEntity> channels = channelMapper.selectList(Wrappers.<ChannelEntity>lambdaQuery()
                .eq(ChannelEntity::getEpisodeId, episodeId)
                .orderByAsc(ChannelEntity::getId));

        return channels.stream().map(this::toChannelVO).collect(Collectors.toList());
    }

    /**
     * 通道详情。
     */
    public ChannelVO getChannel(Long channelId) {
        Long projectId = ProjectContextHolder.require().projectId();
        ChannelEntity channel = channelMapper.selectOne(Wrappers.<ChannelEntity>lambdaQuery()
                .eq(ChannelEntity::getId, channelId)
                .eq(ChannelEntity::getProjectId, projectId));
        if (channel == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toChannelVO(channel);
    }

    /**
     * frame_map 时间轴查询（游标分页，排序 frame_index ASC，跨度 ≤ 10000 帧）。
     */
    public FrameMapVO queryFrames(Long episodeId, Long channelId, Integer from, Integer to, String cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验 Episode 归属
        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getProjectId, projectId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 验证跨度限制
        if (from != null && to != null && (to - from > 10000)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "查询跨度不能超过 10000 帧");
        }

        Integer pageSize = limit != null ? Math.min(limit, 100) : 20;
        Integer cursorFrameIndex = cursor != null ? Integer.parseInt(cursor) : null;

        List<FrameMapEntity> frameMaps = frameMapMapper.selectList(Wrappers.<FrameMapEntity>lambdaQuery()
                .eq(FrameMapEntity::getEpisodeId, episodeId)
                .eq(channelId != null, FrameMapEntity::getChannelId, channelId)
                .ge(from != null, FrameMapEntity::getFrameIndex, from)
                .le(to != null, FrameMapEntity::getFrameIndex, to)
                .gt(cursorFrameIndex != null, FrameMapEntity::getFrameIndex, cursorFrameIndex)
                .orderByAsc(FrameMapEntity::getFrameIndex)
                .last("LIMIT " + (pageSize + 1)));

        boolean hasMore = frameMaps.size() > pageSize;
        if (hasMore) {
            frameMaps = frameMaps.subList(0, pageSize);
        }

        // 按 frame_index 分组聚合通道信息
        Map<Integer, List<FrameMapEntity>> grouped = frameMaps.stream()
                .collect(Collectors.groupingBy(FrameMapEntity::getFrameIndex));

        List<FrameMapVO.FrameMapItemVO> items = grouped.entrySet().stream()
                .map(entry -> {
                    FrameMapVO.FrameMapItemVO item = new FrameMapVO.FrameMapItemVO();
                    item.setFrameIndex(entry.getKey());
                    item.setTimestampUs(entry.getValue().get(0).getTimestampUs());
                    item.setChannels(entry.getValue().stream().map(fm -> {
                        FrameMapVO.FrameMapItemVO.ChannelFrameVO cf = new FrameMapVO.FrameMapItemVO.ChannelFrameVO();
                        cf.setChannelId(fm.getChannelId());
                        cf.setChannelFrameIndex(fm.getChannelFrameIndex());
                        return cf;
                    }).collect(Collectors.toList()));
                    return item;
                })
                .collect(Collectors.toList());

        String nextCursor = hasMore ? items.get(items.size() - 1).getFrameIndex().toString() : null;

        FrameMapVO vo = new FrameMapVO();
        vo.setItems(items);
        vo.setNextCursor(nextCursor);
        vo.setHasMore(hasMore);
        return vo;
    }

    /**
     * 时间戳定位帧索引（工作台 Seek）。
     */
    public FrameLocateVO locateFrames(Long episodeId, Long timestampUs, List<Long> channelIds) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验 Episode 归属
        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getProjectId, projectId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Map<Long, Integer> result = new java.util.HashMap<>();

        if (channelIds != null && !channelIds.isEmpty()) {
            for (Long chId : channelIds) {
                // 查找该通道中 timestamp_us 最接近目标时间戳的帧
                FrameMapEntity frameMap = frameMapMapper.selectOne(Wrappers.<FrameMapEntity>lambdaQuery()
                        .eq(FrameMapEntity::getEpisodeId, episodeId)
                        .eq(FrameMapEntity::getChannelId, chId)
                        .le(FrameMapEntity::getTimestampUs, timestampUs)
                        .orderByDesc(FrameMapEntity::getTimestampUs)
                        .last("LIMIT 1"));
                result.put(chId, frameMap != null ? frameMap.getChannelFrameIndex() : null);
            }
        } else {
            // 查询所有通道
            List<FrameMapEntity> frameMaps = frameMapMapper.selectList(Wrappers.<FrameMapEntity>lambdaQuery()
                    .eq(FrameMapEntity::getEpisodeId, episodeId)
                    .le(FrameMapEntity::getTimestampUs, timestampUs)
                    .orderByDesc(FrameMapEntity::getTimestampUs));

            // 按 channel_id 分组取第一个（最接近的）
            Map<Long, FrameMapEntity> latestByChannel = frameMaps.stream()
                    .collect(Collectors.toMap(
                            FrameMapEntity::getChannelId,
                            fm -> fm,
                            (a, b) -> a));
            latestByChannel.forEach((chId, fm) -> result.put(chId, fm.getChannelFrameIndex()));
        }

        FrameLocateVO vo = new FrameLocateVO();
        vo.setChannelFrameMap(result);
        return vo;
    }

    /**
     * 媒体批量预签名（工作台启动一次取齐）。
     *
     * <p>实际预签名逻辑由 I5 文件存储模块实现，此处仅做参数校验和返回结构组装。
     */
    public PresignBatchVO presignBatch(Long episodeId, PresignBatchDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 校验 Episode 归属
        EpisodeEntity episode = episodeMapper.selectOne(Wrappers.<EpisodeEntity>lambdaQuery()
                .eq(EpisodeEntity::getId, episodeId)
                .eq(EpisodeEntity::getProjectId, projectId));
        if (episode == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验通道归属
        List<Long> channelIds = dto.getItems().stream().map(PresignBatchDTO.PresignItemDTO::getChannelId).distinct().collect(Collectors.toList());
        List<ChannelEntity> channels = channelMapper.selectList(Wrappers.<ChannelEntity>lambdaQuery()
                .eq(ChannelEntity::getEpisodeId, episodeId)
                .in(ChannelEntity::getId, channelIds));
        if (channels.size() != channelIds.size()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "存在不属于该 Episode 的通道");
        }

        // TODO: 调用 I5 文件存储模块生成预签名 URL
        // 暂时返回模拟数据
        List<PresignBatchVO.PresignItemVO> items = dto.getItems().stream().map(item -> {
            PresignBatchVO.PresignItemVO vo = new PresignBatchVO.PresignItemVO();
            vo.setUrl("https://presigned-url-placeholder");
            vo.setExpiresAt(java.time.LocalDateTime.now().plusMinutes(15));
            vo.setPartSize(1024L * 1024 * 8); // 8MB 默认分片
            return vo;
        }).collect(Collectors.toList());

        PresignBatchVO vo = new PresignBatchVO();
        vo.setItems(items);
        return vo;
    }

    /**
     * 单通道预签名（分片/LOD 按需）。
     */
    public PresignBatchVO.PresignItemVO presignChannel(Long channelId, String purpose,
                                                       Integer fromSec, Integer toSec,
                                                       Integer lodLevel) {
        Long projectId = ProjectContextHolder.require().projectId();
        ChannelEntity channel = channelMapper.selectOne(Wrappers.<ChannelEntity>lambdaQuery()
                .eq(ChannelEntity::getId, channelId)
                .eq(ChannelEntity::getProjectId, projectId));
        if (channel == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // TODO: 调用 I5 文件存储模块生成预签名 URL
        PresignBatchVO.PresignItemVO vo = new PresignBatchVO.PresignItemVO();
        vo.setUrl("https://presigned-url-placeholder");
        vo.setExpiresAt(java.time.LocalDateTime.now().plusMinutes(15));
        vo.setPartSize(1024L * 1024 * 8);
        return vo;
    }

    private EpisodeVO toEpisodeDetailVO(EpisodeEntity episode) {
        EpisodeVO vo = new EpisodeVO();
        vo.setId(episode.getId());
        vo.setDatasetId(episode.getDatasetId());
        vo.setProjectId(episode.getProjectId());
        vo.setSceneId(episode.getSceneId());
        vo.setTemplateVersionId(episode.getTemplateVersionId());
        vo.setCalibrationId(episode.getCalibrationId());
        vo.setExternalId(episode.getExternalId());
        vo.setFrameCount(episode.getFrameCount());
        vo.setChannelCount(episode.getChannelCount());
        vo.setDurationSec(episode.getDurationSec());
        vo.setStatus(episode.getStatus());
        vo.setCreatedAt(episode.getCreatedAt());
        vo.setUpdatedAt(episode.getUpdatedAt());

        // 查询通道概要
        List<ChannelEntity> channels = channelMapper.selectList(Wrappers.<ChannelEntity>lambdaQuery()
                .eq(ChannelEntity::getEpisodeId, episode.getId()));
        vo.setChannels(channels.stream().map(c -> {
            EpisodeVO.ChannelSimpleVO csv = new EpisodeVO.ChannelSimpleVO();
            csv.setId(c.getId());
            csv.setChannelType(c.getChannelType());
            csv.setChannelName(c.getChannelName());
            csv.setCodec(c.getCodec());
            csv.setWidth(c.getWidth());
            csv.setHeight(c.getHeight());
            csv.setFps(c.getFps());
            csv.setFrameCount(c.getFrameCount());
            return csv;
        }).collect(Collectors.toList()));

        return vo;
    }

    private ChannelVO toChannelVO(ChannelEntity entity) {
        ChannelVO vo = new ChannelVO();
        vo.setId(entity.getId());
        vo.setEpisodeId(entity.getEpisodeId());
        vo.setProjectId(entity.getProjectId());
        vo.setChannelType(entity.getChannelType());
        vo.setChannelName(entity.getChannelName());
        vo.setCodec(entity.getCodec());
        vo.setWidth(entity.getWidth());
        vo.setHeight(entity.getHeight());
        vo.setFps(entity.getFps());
        vo.setFrameCount(entity.getFrameCount());
        vo.setStoragePath(entity.getStoragePath());
        vo.setCoordinateFrame(entity.getCoordinateFrame());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }
}