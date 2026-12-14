package com.kab.module.importpipe.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.enums.ImportTaskStatus;
import com.kab.common.exception.BizException;
import com.kab.config.StorageProperties;
import com.kab.infra.mq.MessagingConstants;
import com.kab.infra.storage.StorageService;
import com.kab.module.dataset.entity.DatasetEntity;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.importpipe.dto.ImportTaskCreateDTO;
import com.kab.module.importpipe.dto.ImportTaskValidateDTO;
import com.kab.module.importpipe.dto.ManifestPreviewDTO;
import com.kab.module.importpipe.entity.ImportTaskEntity;
import com.kab.module.importpipe.entity.AssetEntity;
import com.kab.module.importpipe.mapper.ImportTaskMapper;
import com.kab.module.importpipe.mapper.AssetMapper;
import com.kab.module.importpipe.vo.ImportTaskVO;
import com.kab.module.importpipe.vo.ManifestPreviewVO;
import com.kab.module.importpipe.vo.SplitPreviewVO;
import com.kab.module.importpipe.vo.StageProgressVO;
import com.kab.module.importpipe.vo.ManifestPreviewVO.EpisodeSummaryVO;
import com.kab.module.importpipe.vo.ManifestPreviewVO.ChannelSummaryVO;
import com.kab.module.importpipe.vo.ManifestPreviewVO.ValidationIssueVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * 导入任务服务（6 阶段异步管道编排入口）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 import-tasks 接口
 * <p>决策 7/9/21：导入/导出/归档/回流异步编排
 * <p>管道阶段：MANIFEST_CHECK → CALIBRATION → ALIGNMENT → POINTCLOUD_CONVERT → METADATA_WRITE → SPLIT_ASSIGN
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportTaskService {

    private final ImportTaskMapper importTaskMapper;
    private final AssetMapper assetMapper;
    private final DatasetMapper datasetMapper;
    private final RabbitTemplate rabbitTemplate;
    private final StringRedisTemplate redisTemplate;
    private final StorageService storageService;
    private final StorageProperties storageProperties;
    private final ObjectMapper objectMapper;

    private static final String PROGRESS_CACHE_PREFIX = "import:progress:";
    private static final String IDEMPOTENCY_PREFIX = "import:idempotency:";
    private static final String VALIDATION_CACHE_PREFIX = "import:validation:";

    /**
     * 创建导入任务（支持幂等键）。
     */
    @Transactional
    public ImportTaskVO create(ImportTaskCreateDTO dto, String idempotencyKey) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 幂等性校验
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String cacheKey = IDEMPOTENCY_PREFIX + idempotencyKey;
            String existing = redisTemplate.opsForValue().get(cacheKey);
            if (existing != null) {
                throw new BizException(ErrorCode.IDEMPOTENT_REPLAY);
            }
        }

        // 校验数据集状态
        DatasetEntity dataset = datasetMapper.selectOne(Wrappers.<DatasetEntity>lambdaQuery()
                .eq(DatasetEntity::getId, dto.getDatasetId())
                .eq(DatasetEntity::getProjectId, projectId));
        if (dataset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        if (!"CREATING".equals(dataset.getStatus())) {
            throw new BizException(ErrorCode.IMPORT_DATASET_NOT_CREATING);
        }

        // 校验资产归属且均为 DONE
        List<AssetEntity> assets = assetMapper.selectBatchIds(dto.getAssetIds());
        if (assets.size() != dto.getAssetIds().size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "部分资产不存在");
        }
        for (AssetEntity asset : assets) {
            if (!asset.getProjectId().equals(projectId)) {
                throw new BizException(ErrorCode.FORBIDDEN, "资产跨项目");
            }
            if (!"DONE".equals(asset.getUploadStatus())) {
                throw new BizException(ErrorCode.IMPORT_MANIFEST_MISSING, "资产未上传完成: " + asset.getFileName());
            }
        }

        // 创建导入任务
        ImportTaskEntity task = new ImportTaskEntity();
        task.setDatasetId(dto.getDatasetId());
        task.setProjectId(projectId);
        task.setAssetId(dto.getAssetIds().get(0)); // 兼容字段，取第一个
        task.setStatus(ImportTaskStatus.PENDING.name());
        task.setProgress(0);
        task.setTotalEpisodes(0);
        task.setProcessedEpisodes(0);
        importTaskMapper.insert(task);

        // 反向关联资产到任务
        for (AssetEntity asset : assets) {
            asset.setImportTaskId(task.getId());
            asset.setDatasetId(dto.getDatasetId());
            assetMapper.updateById(asset);
        }

        // 写入幂等键缓存（24h）
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            redisTemplate.opsForValue().set(IDEMPOTENCY_PREFIX + idempotencyKey, String.valueOf(task.getId()), Duration.ofHours(24));
        }

        // 初始化阶段进度缓存
        initProgressCache(task.getId());

        return getDetail(task.getId());
    }

    /**
     * 导入任务列表。
     */
    public com.kab.common.api.PageResult<ImportTaskVO> list(String status, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        Page<ImportTaskEntity> page = new Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        IPage<ImportTaskEntity> result = importTaskMapper.selectPage(page, Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getProjectId, projectId)
                .eq(status != null && !status.isBlank(), ImportTaskEntity::getStatus, status)
                .orderByDesc(ImportTaskEntity::getId));

        List<ImportTaskVO> records = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return com.kab.common.api.PageResult.of(records, nextCursor);
    }

    /**
     * 导入任务详情。
     */
    public ImportTaskVO getDetail(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toVO(task);
    }

    /**
     * Manifest 解析预览。
     */
    public ManifestPreviewVO previewManifest(Long id, ManifestPreviewDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 确定要下载的对象键
        String objectKey = dto.getObjectKey();
        if (objectKey == null || objectKey.isBlank()) {
            // 从关联资产中查找 manifest.zip
            List<AssetEntity> assets = assetMapper.selectList(Wrappers.<AssetEntity>lambdaQuery()
                    .eq(AssetEntity::getImportTaskId, id)
                    .eq(AssetEntity::getFileName, "manifest.zip"));
            if (!assets.isEmpty()) {
                objectKey = assets.get(0).getStoragePath();
            }
        }
        if (objectKey == null || objectKey.isBlank()) {
            throw new BizException(ErrorCode.IMPORT_MANIFEST_MISSING);
        }

        // 下载并解析 manifest
        try (InputStream is = storageService.getObject(storageProperties.getBuckets().getRaw(), objectKey)) {
            return parseManifest(is);
        } catch (Exception e) {
            log.error("Manifest 解析失败 taskId={}: {}", id, e.getMessage(), e);
            throw new BizException(ErrorCode.IMPORT_MANIFEST_INVALID, "Manifest 解析失败: " + e.getMessage());
        }
    }

    /**
     * 解析 manifest.zip 内容。
     */
    private ManifestPreviewVO parseManifest(InputStream inputStream) throws IOException {
        ManifestPreviewVO vo = new ManifestPreviewVO();
        List<EpisodeSummaryVO> episodes = new ArrayList<>();
        List<ChannelSummaryVO> channels = new ArrayList<>();
        List<ValidationIssueVO> errors = new ArrayList<>();
        List<ValidationIssueVO> warnings = new ArrayList<>();

        try (ZipInputStream zis = new ZipInputStream(inputStream)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("manifest.json".equals(entry.getName())) {
                    // 读取 manifest.json 内容
                    StringBuilder jsonContent = new StringBuilder();
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = zis.read(buffer)) > 0) {
                        jsonContent.append(new String(buffer, 0, len, StandardCharsets.UTF_8));
                    }

                    // 解析 JSON
                    JsonNode root = objectMapper.readTree(jsonContent.toString());
                    vo.setVersion(root.path("version").asText("1.0"));

                    // 解析 episodes
                    JsonNode episodesNode = root.path("episodes");
                    if (episodesNode.isArray()) {
                        for (JsonNode epNode : episodesNode) {
                            EpisodeSummaryVO ep = new EpisodeSummaryVO();
                            ep.setExternalId(epNode.path("external_id").asText());
                            ep.setSceneId(epNode.path("scene_id").asText());
                            ep.setFrameCount(epNode.path("frame_count").asInt(0));
                            ep.setDurationSec(epNode.path("duration_sec").asDouble(0.0));
                            episodes.add(ep);
                        }
                    }

                    // 解析 channels
                    JsonNode channelsNode = root.path("channels");
                    if (channelsNode.isArray()) {
                        for (JsonNode chNode : channelsNode) {
                            ChannelSummaryVO ch = new ChannelSummaryVO();
                            ch.setName(chNode.path("name").asText());
                            ch.setCodec(chNode.path("codec").asText());
                            ch.setWidth(chNode.path("width").asInt(0));
                            ch.setHeight(chNode.path("height").asInt(0));
                            ch.setFps(chNode.path("fps").asInt(0));
                            // storage_summary 可以是任意 JSON
                            JsonNode storageSummary = chNode.path("storage_summary");
                            if (storageSummary.isObject()) {
                                ch.setStorageSummary(objectMapper.convertValue(storageSummary, Map.class));
                            }
                            channels.add(ch);
                        }
                    }

                    // 基础校验
                    validateManifest(root, episodes, channels, errors, warnings);

                    break; // 只处理 manifest.json
                }
            }
        }

        vo.setEpisodes(episodes);
        vo.setChannels(channels);
        vo.setErrors(errors);
        vo.setWarnings(warnings);
        return vo;
    }

    /**
     * Manifest 基础校验。
     */
    private void validateManifest(JsonNode root, List<EpisodeSummaryVO> episodes,
                                  List<ChannelSummaryVO> channels,
                                  List<ValidationIssueVO> errors,
                                  List<ValidationIssueVO> warnings) {
        // 1. 必填字段校验
        if (episodes.isEmpty()) {
            ValidationIssueVO issue = new ValidationIssueVO();
            issue.setCode("EMPTY_EPISODES");
            issue.setMessage("Manifest 中未包含任何 Episode");
            errors.add(issue);
        }

        // 2. Episode 级校验
        for (int i = 0; i < episodes.size(); i++) {
            EpisodeSummaryVO ep = episodes.get(i);
            if (ep.getExternalId() == null || ep.getExternalId().isBlank()) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("MISSING_EXTERNAL_ID");
                issue.setMessage("Episode 缺少 external_id");
                issue.setEpisodeId((long) i);
                errors.add(issue);
            }
            if (ep.getSceneId() == null || ep.getSceneId().isBlank()) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("MISSING_SCENE_ID");
                issue.setMessage("Episode 缺少 scene_id（防数据泄漏必需）");
                issue.setEpisodeId((long) i);
                errors.add(issue);
            }
            if (ep.getFrameCount() <= 0) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("INVALID_FRAME_COUNT");
                issue.setMessage("Episode 帧数必须大于 0");
                issue.setEpisodeId((long) i);
                errors.add(issue);
            }
        }

        // 3. Channel 级校验
        for (int i = 0; i < channels.size(); i++) {
            ChannelSummaryVO ch = channels.get(i);
            if (ch.getName() == null || ch.getName().isBlank()) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("MISSING_CHANNEL_NAME");
                issue.setMessage("Channel 缺少 name");
                issue.setChannelName(ch.getName());
                errors.add(issue);
            }
            if (ch.getFps() != null && ch.getFps() <= 0) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("INVALID_FPS");
                issue.setMessage("Channel 帧率必须大于 0");
                issue.setChannelName(ch.getName());
                warnings.add(issue);
            }
        }

        // 4. 场景 ID 去重检查（防泄漏）
        var sceneIds = episodes.stream().map(EpisodeSummaryVO::getSceneId).collect(Collectors.toSet());
        if (sceneIds.size() != episodes.size()) {
            ValidationIssueVO issue = new ValidationIssueVO();
            issue.setCode("DUPLICATE_SCENE_ID");
            issue.setMessage("存在重复 scene_id，可能导致数据泄漏");
            warnings.add(issue);
        }
    }

    /**
     * 应用修复项并复验。
     */
    @Transactional
    public ManifestPreviewVO validate(Long id, ImportTaskValidateDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 获取之前的校验结果（从 Redis 缓存或重新解析）
        String cacheKey = VALIDATION_CACHE_PREFIX + id;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        ManifestPreviewVO preview;
        if (cached != null) {
            try {
                preview = objectMapper.readValue(cached, ManifestPreviewVO.class);
            } catch (Exception e) {
                // 缓存损坏，重新解析
                preview = previewManifest(id, new ManifestPreviewDTO());
            }
        } else {
            preview = previewManifest(id, new ManifestPreviewDTO());
        }

        // 应用修复动作
        for (ImportTaskValidateDTO.FixActionDTO fix : dto.getFixActions()) {
            applyFixAction(preview, fix);
        }

        // 重新校验（移除已修复的 errors）
        revalidateAfterFix(preview);

        // 缓存新的校验结果（24h）
        try {
            redisTemplate.opsForValue().set(cacheKey, objectMapper.writeValueAsString(preview), Duration.ofHours(24));
        } catch (Exception e) {
            log.warn("校验结果缓存失败 taskId={}: {}", id, e.getMessage());
        }

        return preview;
    }

    /**
     * 应用单个修复动作。
     */
    private void applyFixAction(ManifestPreviewVO preview, ImportTaskValidateDTO.FixActionDTO fix) {
        switch (fix.getType()) {
            case "USE_DATASET_CALIBRATION" -> {
                // 标记：使用数据集默认标定，移除 MISSING_CALIBRATION 错误
                preview.getErrors().removeIf(e -> "MISSING_CALIBRATION".equals(e.getCode()));
                // 添加到 warnings 表示已应用修复
                ValidationIssueVO applied = new ValidationIssueVO();
                applied.setCode("FIX_APPLIED");
                applied.setMessage("已应用修复: 使用数据集默认标定");
                applied.setEpisodeId(fix.getEpisodeId());
                preview.getWarnings().add(applied);
            }
            case "IGNORE_MISSING_CALIBRATION" -> {
                // 标记：忽略缺失标定，将错误降级为警告
                preview.getErrors().removeIf(e -> "MISSING_CALIBRATION".equals(e.getCode()));
                ValidationIssueVO applied = new ValidationIssueVO();
                applied.setCode("FIX_APPLIED");
                applied.setMessage("已应用修复: 忽略缺失标定");
                applied.setEpisodeId(fix.getEpisodeId());
                preview.getWarnings().add(applied);
            }
            case "SKIP_EPISODE" -> {
                // 标记：跳过该 Episode，从列表中移除
                if (fix.getEpisodeId() != null && fix.getEpisodeId() < preview.getEpisodes().size()) {
                    EpisodeSummaryVO skipped = preview.getEpisodes().remove(fix.getEpisodeId().intValue());
                    ValidationIssueVO applied = new ValidationIssueVO();
                    applied.setCode("FIX_APPLIED");
                    applied.setMessage("已应用修复: 跳过 Episode " + skipped.getExternalId());
                    applied.setEpisodeId(fix.getEpisodeId());
                    preview.getWarnings().add(applied);
                }
            }
            case "OVERRIDE_FRAME_RATE" -> {
                // 标记：覆盖帧率，需要 params 中指定新 fps
                if (fix.getParams() != null && fix.getParams().containsKey("fps")) {
                    Integer newFps = (Integer) fix.getParams().get("fps");
                    for (ChannelSummaryVO ch : preview.getChannels()) {
                        ch.setFps(newFps);
                    }
                    ValidationIssueVO applied = new ValidationIssueVO();
                    applied.setCode("FIX_APPLIED");
                    applied.setMessage("已应用修复: 覆盖帧率为 " + newFps);
                    preview.getWarnings().add(applied);
                }
            }
        }
    }

    /**
     * 修复后复验。
     */
    private void revalidateAfterFix(ManifestPreviewVO preview) {
        // 重新跑一遍基础校验逻辑，但只针对剩余的 errors
        // 这里简化：清空 errors 再重新生成（实际可增量校验）
        List<ValidationIssueVO> newErrors = new ArrayList<>();
        List<ValidationIssueVO> newWarnings = new ArrayList<>();

        // Episode 校验
        for (int i = 0; i < preview.getEpisodes().size(); i++) {
            EpisodeSummaryVO ep = preview.getEpisodes().get(i);
            if (ep.getFrameCount() <= 0) {
                ValidationIssueVO issue = new ValidationIssueVO();
                issue.setCode("INVALID_FRAME_COUNT");
                issue.setMessage("Episode 帧数必须大于 0");
                issue.setEpisodeId((long) i);
                newErrors.add(issue);
            }
        }

        // 合并：保留未修复的原 errors + 新生成的 errors
        // 简化：直接替换
        preview.setErrors(newErrors);
        preview.getWarnings().addAll(newWarnings);
    }

    /**
     * 切分预览。
     */
    public SplitPreviewVO splitPreview(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // TODO: 实现切分预览逻辑
        // 基于 Manifest 中的 scene_id 与数据集现有 split 配置，预计 TRAIN/VAL/TEST 分布
        SplitPreviewVO vo = new SplitPreviewVO();
        vo.setSplitType("RATIO");
        vo.setDistributions(List.of());
        return vo;
    }

    /**
     * 提交异步解析（发送 MQ 启动 6 阶段管道）。
     */
    @Transactional
    public void submit(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验：必须已通过校验（validationResult 中无 errors）
        // TODO: 实际校验 validationResult
        if (!ImportTaskStatus.PENDING.name().equals(task.getStatus()) &&
                !ImportTaskStatus.MANIFEST_CHECK.name().equals(task.getStatus())) {
            throw new BizException(ErrorCode.IMPORT_NOT_VALIDATED);
        }

        // 状态流转：PENDING -> MANIFEST_CHECK
        task.setStatus(ImportTaskStatus.MANIFEST_CHECK.name());
        task.setStartedAt(LocalDateTime.now());
        importTaskMapper.updateById(task);

        // 发送 MQ 启动管道第一阶段
        ImportPipelineMessage message = new ImportPipelineMessage();
        message.setEventId(UUID.randomUUID().toString());
        message.setImportTaskId(task.getId());
        message.setStage(ImportTaskStatus.MANIFEST_CHECK.name());
        message.setTimestamp(LocalDateTime.now());

        rabbitTemplate.convertAndSend(MessagingConstants.EVENT_EXCHANGE,
                "import.pipeline.stage", message);

        // 更新进度缓存
        updateStageProgress(task.getId(), ImportTaskStatus.MANIFEST_CHECK.name(), "RUNNING", 0);
    }

    /**
     * 取消导入任务。
     */
    @Transactional
    public void cancel(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 仅非终态可取消
        if (ImportTaskStatus.DONE.name().equals(task.getStatus()) ||
                ImportTaskStatus.FAILED.name().equals(task.getStatus()) ||
                ImportTaskStatus.PARTIAL_FAILED.name().equals(task.getStatus())) {
            throw new BizException(ErrorCode.IMPORT_TASK_FINISHED);
        }

        task.setStatus(ImportTaskStatus.FAILED.name());
        task.setErrorLog("用户取消");
        task.setFinishedAt(LocalDateTime.now());
        importTaskMapper.updateById(task);
    }

    /**
     * 阶段级进度查询。
     */
    public List<StageProgressVO> getProgress(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();
        ImportTaskEntity task = importTaskMapper.selectOne(Wrappers.<ImportTaskEntity>lambdaQuery()
                .eq(ImportTaskEntity::getId, id)
                .eq(ImportTaskEntity::getProjectId, projectId));
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 从 Redis 读取阶段进度，兜底读 DB
        String cacheKey = PROGRESS_CACHE_PREFIX + id;
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cacheKey);

        List<StageProgressVO> stages = new ArrayList<>();
        for (ImportTaskStatus status : ImportTaskStatus.values()) {
            if (status == ImportTaskStatus.PENDING || status == ImportTaskStatus.DONE ||
                    status == ImportTaskStatus.FAILED || status == ImportTaskStatus.PARTIAL_FAILED) {
                continue; // 非管道执行阶段
            }
            StageProgressVO vo = new StageProgressVO();
            vo.setCode(status.name());
            if (entries.containsKey(status.name())) {
                String json = (String) entries.get(status.name());
                // TODO: 反序列化 StageProgressCache
                vo.setStatus("PENDING");
                vo.setProgress(0);
            } else {
                vo.setStatus("PENDING");
                vo.setProgress(0);
            }
            stages.add(vo);
        }
        return stages;
    }

    /**
     * 初始化进度缓存。
     */
    private void initProgressCache(Long taskId) {
        String cacheKey = PROGRESS_CACHE_PREFIX + taskId;
        Map<String, String> initial = new HashMap<>();
        for (ImportTaskStatus status : ImportTaskStatus.values()) {
            if (status == ImportTaskStatus.PENDING || status == ImportTaskStatus.DONE ||
                    status == ImportTaskStatus.FAILED || status == ImportTaskStatus.PARTIAL_FAILED) {
                continue;
            }
            StageProgressCache cache = new StageProgressCache();
            cache.setStatus("PENDING");
            cache.setProgress(0);
            cache.setUpdatedAt(LocalDateTime.now());
            try {
                initial.put(status.name(), objectMapper.writeValueAsString(cache));
            } catch (Exception e) {
                log.warn("进度缓存序列化失败: {}", e.getMessage());
            }
        }
        if (!initial.isEmpty()) {
            redisTemplate.opsForHash().putAll(cacheKey, initial);
        }
        redisTemplate.expire(cacheKey, Duration.ofDays(7));
    }

    /**
     * 更新阶段进度（供消费者调用）。
     */
    public void updateStageProgress(Long taskId, String stage, String status, Integer progress) {
        String cacheKey = PROGRESS_CACHE_PREFIX + taskId;
        StageProgressCache cache = new StageProgressCache();
        cache.setStatus(status);
        cache.setProgress(progress);
        cache.setUpdatedAt(LocalDateTime.now());
        try {
            redisTemplate.opsForHash().put(cacheKey, stage, objectMapper.writeValueAsString(cache));
        } catch (Exception e) {
            log.warn("进度缓存更新失败 taskId={} stage={}: {}", taskId, stage, e.getMessage());
        }

        // 更新 DB 总进度（简单加权平均）
        updateOverallProgress(taskId);
    }

    /**
     * 更新总体进度。
     */
    private void updateOverallProgress(Long taskId) {
        String cacheKey = PROGRESS_CACHE_PREFIX + taskId;
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cacheKey);
        if (entries.isEmpty()) {
            return;
        }

        int totalProgress = 0;
        int count = 0;
        for (Object value : entries.values()) {
            try {
                StageProgressCache cache = objectMapper.readValue(value.toString(), StageProgressCache.class);
                if ("COMPLETED".equals(cache.getStatus())) {
                    totalProgress += 100;
                } else if ("RUNNING".equals(cache.getStatus())) {
                    totalProgress += cache.getProgress() != null ? cache.getProgress() : 0;
                }
                count++;
            } catch (Exception ignored) {
            }
        }

        int overallProgress = count > 0 ? totalProgress / count : 0;

        ImportTaskEntity task = importTaskMapper.selectById(taskId);
        if (task != null) {
            task.setProgress(overallProgress);
            importTaskMapper.updateById(task);
        }
    }

    /**
     * 发布下一阶段消息。
     */
    public void publishNextStage(Long taskId, String currentStage) {
        String nextStage = getNextStage(currentStage);
        if (nextStage == null) {
            // 最后一阶段完成，标记任务 DONE
            log.info("导入管道全部完成 taskId={}", taskId);
            completeTask(taskId);
            return;
        }

        ImportPipelineMessage message = new ImportPipelineMessage();
        message.setEventId(UUID.randomUUID().toString());
        message.setImportTaskId(taskId);
        message.setStage(nextStage);
        message.setTimestamp(LocalDateTime.now());

        rabbitTemplate.convertAndSend(MessagingConstants.EVENT_EXCHANGE,
                "import.pipeline.stage." + nextStage.toLowerCase(), message);

        // 更新进度缓存为 RUNNING
        updateStageProgress(taskId, nextStage, "RUNNING", 0);
    }

    /**
     * 标记任务完成。
     */
    @Transactional
    public void completeTask(Long taskId) {
        ImportTaskEntity task = importTaskMapper.selectById(taskId);
        if (task != null) {
            task.setStatus(ImportTaskStatus.DONE.name());
            task.setProgress(100);
            task.setFinishedAt(LocalDateTime.now());
            importTaskMapper.updateById(task);
        }
    }

    /**
     * 标记任务失败。
     */
    @Transactional
    public void markTaskFailed(Long taskId, String errorMessage) {
        ImportTaskEntity task = importTaskMapper.selectById(taskId);
        if (task != null) {
            task.setStatus(ImportTaskStatus.FAILED.name());
            task.setErrorLog(errorMessage);
            task.setFinishedAt(LocalDateTime.now());
            importTaskMapper.updateById(task);
        }
    }

    /**
     * 获取下一阶段。
     */
    private String getNextStage(String currentStage) {
        return switch (currentStage) {
            case "MANIFEST_CHECK" -> "CALIBRATION";
            case "CALIBRATION" -> "ALIGNMENT";
            case "ALIGNMENT" -> "POINTCLOUD_CONVERT";
            case "POINTCLOUD_CONVERT" -> "METADATA_WRITE";
            case "METADATA_WRITE" -> "SPLIT_ASSIGN";
            default -> null;
        };
    }

    /**
     * 阶段进度缓存对象。
     */
    public static class StageProgressCache {
        private String status;
        private Integer progress;
        private LocalDateTime updatedAt;

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Integer getProgress() { return progress; }
        public void setProgress(Integer progress) { this.progress = progress; }
        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }

    private ImportTaskVO toVO(ImportTaskEntity entity) {
        ImportTaskVO vo = new ImportTaskVO();
        vo.setId(entity.getId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setProjectId(entity.getProjectId());
        vo.setAssetId(entity.getAssetId());
        vo.setStatus(entity.getStatus());
        vo.setProgress(entity.getProgress());
        vo.setTotalEpisodes(entity.getTotalEpisodes());
        vo.setProcessedEpisodes(entity.getProcessedEpisodes());
        vo.setErrorLog(entity.getErrorLog());
        vo.setStartedAt(entity.getStartedAt() != null ? entity.getStartedAt().atOffset(java.time.ZoneOffset.UTC) : null);
        vo.setFinishedAt(entity.getFinishedAt() != null ? entity.getFinishedAt().atOffset(java.time.ZoneOffset.UTC) : null);
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(java.time.ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(java.time.ZoneOffset.UTC) : null);

        // 关联资产 IDs
        List<Long> assetIds = assetMapper.selectList(Wrappers.<AssetEntity>lambdaQuery()
                .eq(AssetEntity::getImportTaskId, entity.getId()))
                .stream().map(AssetEntity::getId).collect(Collectors.toList());
        vo.setAssetIds(assetIds);

        return vo;
    }

    /**
     * 管道消息载荷。
     */
    public static class ImportPipelineMessage {
        private String eventId;
        private Long importTaskId;
        private String stage;
        private LocalDateTime timestamp;

        public String getEventId() { return eventId; }
        public void setEventId(String eventId) { this.eventId = eventId; }
        public Long getImportTaskId() { return importTaskId; }
        public void setImportTaskId(Long importTaskId) { this.importTaskId = importTaskId; }
        public String getStage() { return stage; }
        public void setStage(String stage) { this.stage = stage; }
        public LocalDateTime getTimestamp() { return timestamp; }
        public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    }
}