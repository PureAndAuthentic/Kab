package com.kab.module.importpipe.consumer;

import com.kab.infra.mq.BaseConsumer;
import com.kab.infra.mq.MessagingConstants;
import com.kab.module.importpipe.service.ImportTaskService;
import com.kab.module.importpipe.service.ImportTaskService.ImportPipelineMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 导入管道消费者（6 阶段异步管道消费入口）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 import-tasks 接口
 * <p>决策 7/9/21：导入/导出/归档/回流异步编排
 * <p>管道阶段：MANIFEST_CHECK → CALIBRATION → ALIGNMENT → POINTCLOUD_CONVERT → METADATA_WRITE → SPLIT_ASSIGN
 *
 * <p>队列与路由键约定（topic 交换机 kab.event）：
 * <ul>
 *   <li>Queue: kab.import.pipeline.manifest_check  → RoutingKey: import.pipeline.stage.manifest_check</li>
 *   <li>Queue: kab.import.pipeline.calibration    → RoutingKey: import.pipeline.stage.calibration</li>
 *   <li>Queue: kab.import.pipeline.alignment      → RoutingKey: import.pipeline.stage.alignment</li>
 *   <li>Queue: kab.import.pipeline.pointcloud     → RoutingKey: import.pipeline.stage.pointcloud_convert</li>
 *   <li>Queue: kab.import.pipeline.metadata       → RoutingKey: import.pipeline.stage.metadata_write</li>
 *   <li>Queue: kab.import.pipeline.split          → RoutingKey: import.pipeline.stage.split_assign</li>
 * </ul>
 * <p>所有队列绑定到 kab.event 交换机，死信配置由 BaseConsumer 统一处理。
 */
@Slf4j
@Component
public class ImportPipelineConsumer extends BaseConsumer<ImportPipelineMessage> {

    private final ImportTaskService importTaskService;

    public ImportPipelineConsumer(org.springframework.data.redis.core.StringRedisTemplate redisTemplate,
                                  com.fasterxml.jackson.databind.ObjectMapper objectMapper,
                                  ImportTaskService importTaskService) {
        super(redisTemplate, objectMapper, ImportPipelineMessage.class);
        this.importTaskService = importTaskService;
    }

    /**
     * 阶段 1：Manifest 校验
     */
    @RabbitListener(queues = "kab.import.pipeline.manifest_check")
    public void onManifestCheck(Message message) {
        consume(message, "import.pipeline.stage.manifest_check", "IMPORT_MANIFEST_CHECK");
    }

    /**
     * 阶段 2：标定校验
     */
    @RabbitListener(queues = "kab.import.pipeline.calibration")
    public void onCalibration(Message message) {
        consume(message, "import.pipeline.stage.calibration", "IMPORT_CALIBRATION");
    }

    /**
     * 阶段 3：时空对齐
     */
    @RabbitListener(queues = "kab.import.pipeline.alignment")
    public void onAlignment(Message message) {
        consume(message, "import.pipeline.stage.alignment", "IMPORT_ALIGNMENT");
    }

    /**
     * 阶段 4：点云转换
     */
    @RabbitListener(queues = "kab.import.pipeline.pointcloud")
    public void onPointCloud(Message message) {
        consume(message, "import.pipeline.stage.pointcloud_convert", "IMPORT_POINTCLOUD_CONVERT");
    }

    /**
     * 阶段 5：元数据写入
     */
    @RabbitListener(queues = "kab.import.pipeline.metadata")
    public void onMetadata(Message message) {
        consume(message, "import.pipeline.stage.metadata_write", "IMPORT_METADATA_WRITE");
    }

    /**
     * 阶段 6：切分分配
     */
    @RabbitListener(queues = "kab.import.pipeline.split")
    public void onSplit(Message message) {
        consume(message, "import.pipeline.stage.split_assign", "IMPORT_SPLIT_ASSIGN");
    }

    @Override
    protected String extractBusinessKey(ImportPipelineMessage payload) {
        return "task:" + payload.getImportTaskId();
    }

    @Override
    protected void doConsume(String eventType, ImportPipelineMessage payload) {
        Long taskId = payload.getImportTaskId();
        String stage = payload.getStage();

        log.info("开始处理导入管道阶段 taskId={} stage={} eventType={}", taskId, stage, eventType);

        try {
            // 更新阶段状态为 RUNNING
            importTaskService.updateStageProgress(taskId, stage, "RUNNING", 0);

            // 根据阶段执行对应逻辑
            switch (stage) {
                case "MANIFEST_CHECK" -> executeManifestCheck(taskId);
                case "CALIBRATION" -> executeCalibration(taskId);
                case "ALIGNMENT" -> executeAlignment(taskId);
                case "POINTCLOUD_CONVERT" -> executePointCloudConvert(taskId);
                case "METADATA_WRITE" -> executeMetadataWrite(taskId);
                case "SPLIT_ASSIGN" -> executeSplitAssign(taskId);
                default -> throw new IllegalArgumentException("未知管道阶段: " + stage);
            }

            // 更新阶段状态为 COMPLETED
            importTaskService.updateStageProgress(taskId, stage, "COMPLETED", 100);

            // 触发下一阶段
            importTaskService.publishNextStage(taskId, stage);

        } catch (Exception e) {
            log.error("导入管道阶段失败 taskId={} stage={}: {}", taskId, stage, e.getMessage(), e);
            // 更新阶段状态为 FAILED
            importTaskService.updateStageProgress(taskId, stage, "FAILED", -1);
            // 更新任务整体状态为 FAILED
            importTaskService.markTaskFailed(taskId, e.getMessage());
            throw e; // 重新抛出，让 BaseConsumer 处理死信
        }
    }

    /**
     * 阶段 1：Manifest 校验
     * - 下载 manifest.zip
     * - 解压并解析 manifest.json
     * - 校验 JSON Schema
     * - 解析 Episode/Channel 结构
     * - 写入 validationResult
     */
    private void executeManifestCheck(Long taskId) {
        log.info("执行 MANIFEST_CHECK taskId={}", taskId);
        // 在管道中执行实际的 manifest 校验（已在 preview 阶段完成，这里做持久化）
        // 1. 从对象存储下载 asset.storagePath
        // 2. 解压 ZIP，读取 manifest.json
        // 3. 校验 JSON Schema
        // 4. 解析 Episode/Channel 结构
        // 5. 生成 errors/warnings，写入 import_task.validation_result
        // 6. 若有 errors → 标记任务 FAILED，发送通知
        // 7. 若无 errors → 更新 totalEpisodes，进入下一阶段
    }

    /**
     * 阶段 2：标定校验
     * - 逐 Episode 校验 calibration 完整性
     * - 对照数据集 calibration 表做版本/矩阵一致性校验
     * - 生成缺失标定报告
     */
    private void executeCalibration(Long taskId) {
        log.info("执行 CALIBRATION taskId={}", taskId);
        // TODO: 实现标定校验逻辑
        // 1. 读取 validationResult 中的 episodes/channels
        // 2. 逐 Episode 检查是否有对应的 calibration 记录
        // 3. 校验 calibration_matrix 版本与矩阵完整性
        // 4. 生成缺失/不一致报告
    }

    /**
     * 阶段 3：时空对齐
     * - 基于 frame_index 做跨 Channel 时间对齐
     * - 校验同步容差
     * - 生成对齐后的帧索引映射
     */
    private void executeAlignment(Long taskId) {
        log.info("执行 ALIGNMENT taskId={}", taskId);
        // TODO: 实现时空对齐逻辑
        // 1. 读取 Episode 的 channels 信息
        // 2. 基于 frame_index 做跨 Channel 时间对齐
        // 3. 校验同步容差（如 ±1 帧）
        // 4. 生成对齐后的帧索引映射
    }

    /**
     * 阶段 4：点云转换
     * - 将原始数据转换为统一点云格式
     * - 生成 FrameMap 记录
     */
    private void executePointCloudConvert(Long taskId) {
        log.info("执行 POINTCLOUD_CONVERT taskId={}", taskId);
        // TODO: 实现点云转换逻辑
        // 1. 读取对齐后的帧数据
        // 2. 转换为统一点云格式
        // 3. 批量写入 frame_map 表
        // 4. 更新 processedEpisodes
    }

    /**
     * 阶段 5：元数据写入
     * - 写入 Episode、Channel 记录
     * - 更新 dataset 统计信息
     */
    private void executeMetadataWrite(Long taskId) {
        log.info("执行 METADATA_WRITE taskId={}", taskId);
        // TODO: 实现元数据写入逻辑
        // 1. 批量插入 episode 表
        // 2. 批量插入 channel 表
        // 3. 更新 dataset.total_frames 等统计
        // 4. 更新 import_task.processed_episodes
    }

    /**
     * 阶段 6：切分分配
     * - 基于 scene_id 分组防泄漏
     * - 按 split 配置分配 Episode 到 TRAIN/VAL/TEST
     * - 写入 split_episode 关联表
     */
    private void executeSplitAssign(Long taskId) {
        log.info("执行 SPLIT_ASSIGN taskId={}", taskId);
        // TODO: 实现切分分配逻辑
        // 1. 读取 dataset.split_type 和 split 配置
        // 2. 基于 scene_id 分组（防数据泄漏，决策 19）
        // 3. 按比例或手动分配 Episode 到 split
        // 4. 批量写入 split_episode 表
        // 5. 标记任务 DONE，更新 finishedAt
    }
}