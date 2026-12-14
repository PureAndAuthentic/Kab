package com.kab.module.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 提示词版本 VO。
 */
@Data
@Schema(description = "提示词版本")
public class PromptVersionVO {

    @Schema(description = "版本 ID", example = "1")
    private Long id;

    @Schema(description = "项目 ID", example = "1")
    private Long projectId;

    @Schema(description = "版本号", example = "v2.0")
    private String versionNo;

    @Schema(description = "版本名称", example = "检测提示词 v1")
    private String name;

    @Schema(description = "提示词全文")
    private String content;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;

    @Schema(description = "状态：ACTIVE / ARCHIVED", example = "ACTIVE")
    private String status;

    @Schema(description = "创建时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-12-13T08:00:00Z")
    private OffsetDateTime updatedAt;
}