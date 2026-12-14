package com.kab.module.dashboard.service;

import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.infra.cache.CacheClient;
import com.kab.infra.cache.RedisKeys;
import com.kab.module.account.mapper.ProjectMapper;
import com.kab.module.account.mapper.ProjectMemberMapper;
import com.kab.module.annotation.mapper.AnnotationMapper;
import com.kab.module.dataset.mapper.DatasetMapper;
import com.kab.module.dataset.mapper.EpisodeMapper;
import com.kab.module.export.mapper.ExportTaskMapper;
import com.kab.module.importpipe.mapper.ImportTaskMapper;
import com.kab.module.review.mapper.ReviewRecordMapper;
import com.kab.module.review.mapper.QCRecordMapper;
import com.kab.module.task.mapper.TaskMapper;
import com.kab.module.version.mapper.ExperimentMapper;
import com.kab.module.dashboard.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 统计看板服务（I4 统计看板模块）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §5.1（核心指标聚合、Redis 缓存、权限分级）、
 * docs/design/04.API接口设计.md §3.7（看板端点、权限与错误码）。
 *
 * <p>策略：核心指标走 Redis 缓存（Cache-Aside，防击穿/穿透），定时任务每分钟刷新；
 * 权限分级：项目成员仅看本项目，OWNER/ADMIN 看项目汇总，种子管理员看全平台。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final CacheClient cacheClient;
    private final StringRedisTemplate redisTemplate;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final DatasetMapper datasetMapper;
    private final EpisodeMapper episodeMapper;
    private final TaskMapper taskMapper;
    private final AnnotationMapper annotationMapper;
    private final ImportTaskMapper importTaskMapper;
    private final ExportTaskMapper exportTaskMapper;
    private final ReviewRecordMapper reviewRecordMapper;
    private final QCRecordMapper qcRecordMapper;
    private final ExperimentMapper experimentMapper;

    /** 概览看板（项目级）。 */
    public ProjectOverviewVO getProjectOverview() {
        ProjectContext context = ProjectContextHolder.require();
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "overview:" + projectId, Duration.ofMinutes(1),
                ProjectOverviewVO.class, () -> buildOverview(projectId, context));
    }

    /** 任务漏斗（项目级）。 */
    public TaskFunnelVO getTaskFunnel() {
        ProjectContext context = ProjectContextHolder.require();
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "funnel:" + projectId, Duration.ofMinutes(1),
                TaskFunnelVO.class, () -> buildFunnel(projectId));
    }

    /** 标注员产能榜（项目级）。 */
    public List<AnnotatorProductivityVO> getAnnotatorProductivity() {
        ProjectContext context = ProjectContextHolder.require();
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "productivity:" + projectId, Duration.ofMinutes(1),
                (Class<List<AnnotatorProductivityVO>>) (Class<?>) List.class,
                () -> buildProductivity(projectId));
    }

    /** 质检合格率趋势（项目级）。 */
    public List<QCTrendVO> getQCTrend(int days) {
        ProjectContext context = ProjectContextHolder.require()
                ;
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "qc_trend:" + projectId + ":" + days, Duration.ofMinutes(5),
                (Class<List<QCTrendVO>>) (Class<?>) List.class,
                () -> buildQCTrend(projectId, days));
    }

    /** 周期趋势（任务创建/完成/驳回/返修）。 */
    public List<CycleTrendVO> getCycleTrend(int days) {
        ProjectContext context = ProjectContextHolder.require();
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "cycle_trend:" + projectId + ":" + days, Duration.ofMinutes(5),
                (Class<List<CycleTrendVO>>) (Class<?>) List.class,
                () -> buildCycleTrend(projectId, days));
    }

    /** 实验/版本指标（项目级）。 */
    public ExperimentMetricsVO getExperimentMetrics() {
        ProjectContext context = ProjectContextHolder.require();
        Long projectId = context.requireProjectId();

        return cacheClient.getOrLoad("dashboard", "experiment_metrics:" + projectId, Duration.ofMinutes(5),
                ExperimentMetricsVO.class, () -> buildExperimentMetrics(projectId));
    }

    /* ==================== 内部构建方法 ==================== */

    private ProjectOverviewVO buildOverview(Long projectId, ProjectContext context) {
        // 数据集统计
        long datasetTotal = datasetMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.dataset.entity.DatasetEntity>lambdaQuery()
                        .eq(com.kab.module.dataset.entity.DatasetEntity::getProjectId, projectId));
        long datasetReady = datasetMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.dataset.entity.DatasetEntity>lambdaQuery()
                        .eq(com.kab.module.dataset.entity.DatasetEntity::getProjectId, projectId)
                        .eq(com.kab.module.dataset.entity.DatasetEntity::getStatus, "READY"));

        // Episode 统计
        long episodeTotal = episodeMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.dataset.entity.EpisodeEntity>lambdaQuery()
                        .eq(com.kab.module.dataset.entity.EpisodeEntity::getProjectId, projectId));

        // 任务统计
        long taskTotal = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId));
        long taskDone = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "DELIVERED"));
        long taskInProgress = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "IN_PROGRESS"));
        long taskPending = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "PENDING"));
        long taskReviewing = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REVIEWING"));
        long taskQcPending = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "QC_PENDING"));
        long taskRework = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REWORK"));

        // 审核驳回率
        long reviewTotal = reviewRecordMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.ReviewRecordEntity>lambdaQuery()
                        .eq(com.kab.module.review.entity.ReviewRecordEntity::getProjectId, projectId));
        long reviewReject = reviewRecordMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.ReviewRecordEntity>lambdaQuery()
                        .eq(com.kab.module.review.entity.ReviewRecordEntity::getProjectId, projectId)
                        .eq(com.kab.module.review.entity.ReviewRecordEntity::getAction, "REJECT"));
        double rejectRate = reviewTotal > 0 ? (double) reviewReject / reviewTotal * 100 : 0;

        // 质检合格率
        long qcTotal = qcRecordMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.QCRecordEntity>lambdaQuery()
                        .eq(com.kab.module.review.entity.QCRecordEntity::getProjectId, projectId));
        long qcPass = qcRecordMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.QCRecordEntity>lambdaQuery()
                        .eq(com.kab.module.review.entity.QCRecordEntity::getProjectId, projectId)
                        .eq(com.kab.module.review.entity.QCRecordEntity::getIsQualified, true));
        double qcPassRate = qcTotal > 0 ? (double) qcPass / qcTotal * 100 : 0;

        // 导入/导出任务
        long importRunning = importTaskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.importpipe.entity.ImportTaskEntity>lambdaQuery()
                        .eq(com.kab.module.importpipe.entity.ImportTaskEntity::getProjectId, projectId)
                        .in(com.kab.module.importpipe.entity.ImportTaskEntity::getStatus, "MANIFEST_CHECK", "CALIBRATION", "ALIGNMENT", "POINTCLOUD_CONVERT", "METADATA_WRITE", "SPLIT_ASSIGN"));
        long exportRunning = exportTaskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.export.entity.ExportTaskEntity>lambdaQuery()
                        .eq(com.kab.module.export.entity.ExportTaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.export.entity.ExportTaskEntity::getStatus, "PROCESSING"));

        return new ProjectOverviewVO(
                projectId,
                datasetTotal, datasetReady,
                episodeTotal,
                taskTotal, taskPending, taskInProgress, taskReviewing, taskQcPending, taskRework, taskDone,
                rejectRate, qcPassRate,
                importRunning, exportRunning
        );
    }

    private TaskFunnelVO buildFunnel(Long projectId) {
        long pending = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "PENDING"));
        long inProgress = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "IN_PROGRESS"));
        long reviewing = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REVIEWING"));
        long qcPending = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "QC_PENDING"));
        long qcInProgress = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "QC_IN_PROGRESS"));
        long delivered = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "DELIVERED"));
        long rework = taskMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                        .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                        .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REWORK"));

        return new TaskFunnelVO(pending, inProgress, reviewing, qcPending, qcInProgress, delivered, rework);
    }

    private List<AnnotatorProductivityVO> buildProductivity(Long projectId) {
        // 查询项目内所有标注员
        List<com.kab.module.account.entity.ProjectMemberEntity> members = projectMemberMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.account.entity.ProjectMemberEntity>lambdaQuery()
                        .eq(com.kab.module.account.entity.ProjectMemberEntity::getProjectId, projectId)
                        .eq(com.kab.module.account.entity.ProjectMemberEntity::getRole, "ANNOTATOR")
                        .eq(com.kab.module.account.entity.ProjectMemberEntity::getStatus, "ACTIVE"));

        return members.stream().map(m -> {
            Long userId = m.getUserId();
            // 该标注员完成的任务数
            long completed = taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                            .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                            .eq(com.kab.module.task.entity.TaskEntity::getAssigneeId, userId)
                            .eq(com.kab.module.task.entity.TaskEntity::getStatus, "DELIVERED"));
            // 该标注员驳回/返修数
            long rework = taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                            .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                            .eq(com.kab.module.task.entity.TaskEntity::getAssigneeId, userId)
                            .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REWORK"));
            // 平均处理时长（简化：completed > 0 时计算）
            double avgDurationHours = 0; // 实际需聚合 task.submit_at - task.waiting_since
            double accuracy = completed > 0 ? (double) (completed - rework) / completed * 100 : 0;

            return new AnnotatorProductivityVO(userId, m.getUserId().toString(), completed, rework, avgDurationHours, accuracy);
        }).collect(Collectors.toList());
    }

    private List<QCTrendVO> buildQCTrend(Long projectId, int days) {
        LocalDateTime start = LocalDate.now(ZoneOffset.UTC).minusDays(days).atStartOfDay();
        // 简化实现：按天聚合 quality_check 表
        // 实际可用 MySQL 窗口函数或预聚合表
        return java.util.stream.IntStream.range(0, days).mapToObj(i -> {
            LocalDate date = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1 - i);
            long total = qcRecordMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.QCRecordEntity>lambdaQuery()
                            .eq(com.kab.module.review.entity.QCRecordEntity::getProjectId, projectId)
                            .ge(com.kab.module.review.entity.QCRecordEntity::getSampledAt, date.atStartOfDay())
                            .lt(com.kab.module.review.entity.QCRecordEntity::getSampledAt, date.plusDays(1).atStartOfDay()));
            long pass = qcRecordMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.QCRecordEntity>lambdaQuery()
                            .eq(com.kab.module.review.entity.QCRecordEntity::getProjectId, projectId)
                            .eq(com.kab.module.review.entity.QCRecordEntity::getIsQualified, true)
                            .ge(com.kab.module.review.entity.QCRecordEntity::getSampledAt, date.atStartOfDay())
                            .lt(com.kab.module.review.entity.QCRecordEntity::getSampledAt, date.plusDays(1).atStartOfDay()));
            return new QCTrendVO(date.toString(), total, pass, total > 0 ? (double) pass / total * 100 : 0);
        }).collect(Collectors.toList());
    }

    private List<CycleTrendVO> buildCycleTrend(Long projectId, int days) {
        return java.util.stream.IntStream.range(0, days).mapToObj(i -> {
            LocalDate date = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1 - i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.plusDays(1).atStartOfDay();

            long created = taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                            .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                            .ge(com.kab.module.task.entity.TaskEntity::getCreatedAt, start)
                            .lt(com.kab.module.task.entity.TaskEntity::getCreatedAt, end));
            long completed = taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                            .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                            .eq(com.kab.module.task.entity.TaskEntity::getStatus, "DELIVERED")
                            .ge(com.kab.module.task.entity.TaskEntity::getUpdatedAt, start)
                            .lt(com.kab.module.task.entity.TaskEntity::getUpdatedAt, end));
            long rejected = reviewRecordMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.review.entity.ReviewRecordEntity>lambdaQuery()
                            .eq(com.kab.module.review.entity.ReviewRecordEntity::getProjectId, projectId)
                            .eq(com.kab.module.review.entity.ReviewRecordEntity::getAction, "REJECT")
                            .ge(com.kab.module.review.entity.ReviewRecordEntity::getReviewedAt, start)
                            .lt(com.kab.module.review.entity.ReviewRecordEntity::getReviewedAt, end));
            long rework = taskMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.task.entity.TaskEntity>lambdaQuery()
                            .eq(com.kab.module.task.entity.TaskEntity::getProjectId, projectId)
                            .eq(com.kab.module.task.entity.TaskEntity::getStatus, "REWORK")
                            .ge(com.kab.module.task.entity.TaskEntity::getUpdatedAt, start)
                            .lt(com.kab.module.task.entity.TaskEntity::getUpdatedAt, end));

            return new CycleTrendVO(date.toString(), created, completed, rejected, rework);
        }).collect(Collectors.toList());
    }

    private ExperimentMetricsVO buildExperimentMetrics(Long projectId) {
        long expTotal = experimentMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.version.entity.ExperimentEntity>lambdaQuery()
                        .eq(com.kab.module.version.entity.ExperimentEntity::getProjectId, projectId));
        long expCompared = experimentMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.kab.module.version.entity.ExperimentEntity>lambdaQuery()
                        .eq(com.kab.module.version.entity.ExperimentEntity::getProjectId, projectId)
                        .eq(com.kab.module.version.entity.ExperimentEntity::getStatus, "COMPARED"));
        long datasetVersionCount = 0; // dataset_version 表
        long modelVersionCount = 0;   // model_version 表
        long reflowCount = 0;         // reflow_trace 表

        return new ExperimentMetricsVO(expTotal, expCompared, datasetVersionCount, modelVersionCount, reflowCount);
    }
}