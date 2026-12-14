package com.kab.module.dashboard.vo;

/**
 * 项目概览看板。
 */
public record ProjectOverviewVO(
        Long projectId,
        long datasetTotal,
        long datasetReady,
        long episodeTotal,
        long taskTotal,
        long taskPending,
        long taskInProgress,
        long taskReviewing,
        long taskQcPending,
        long taskRework,
        long taskDone,
        double rejectRate,
        double qcPassRate,
        long importRunning,
        long exportRunning
) {
}