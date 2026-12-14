package com.kab.module.importpipe.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 资产响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 assets 接口
 */
@Data
@Schema(description = "资产详情")
public class AssetVO {

    @Schema(description = "资产 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "2")
    private Long projectId;

    @Schema(description = "数据集 ID", example = "1")
    private Long datasetId;

    @Schema(description = "关联导入任务 ID", example = "1")
    private Long importTaskId;

    @Schema(description = "文件名", example = "manifest.zip")
    private String fileName;

    @Schema(description = "文件大小（字节）", example = "104857600")
    private Long fileSize;

    @Schema(description = "对象存储路径", example = "import/2026/12/manifest.zip")
    private String storagePath;

    @Schema(description = "ETag 校验", example = "\"d41d8cd98f00b204e9800998ecf8427e\"")
    private String etag;

    @Schema(description = "上传状态", example = "DONE", allowableValues = {"PENDING", "UPLOADING", "DONE", "FAILED"})
    private String uploadStatus;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "创建时间", example = "2026-12-11T08:00:00Z")
    private OffsetDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    @Schema(description = "更新时间", example = "2026-12-11T08:00:00Z")
    private OffsetDateTime updatedAt;

    @Data
    @Schema(description = "下载预签名响应")
    public static class PresignGetVO {

        @Schema(description = "资产 ID", example = "1")
        private Long assetId;

        @Schema(description = "下载预签名 URL")
        private String downloadUrl;

        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        @Schema(description = "过期时间", example = "2026-12-11T09:00:00Z")
        private OffsetDateTime expiresAt;
    }
}