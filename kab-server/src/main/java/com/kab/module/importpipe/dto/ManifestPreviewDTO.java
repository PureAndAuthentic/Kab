package com.kab.module.importpipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Manifest 预览请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /import-tasks/{id}/manifest/preview
 */
@Data
@Schema(description = "Manifest 预览请求")
public class ManifestPreviewDTO {

    @NotBlank(message = "对象存储键不能为空")
    @Schema(description = "对象存储键（storage_path）", example = "import/2026/12/manifest.zip", requiredMode = Schema.RequiredMode.REQUIRED)
    private String objectKey;
}