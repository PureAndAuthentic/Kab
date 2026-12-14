package com.kab.module.importpipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 资产预签名上传请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /assets/presign
 */
@Data
@Schema(description = "资产预签名上传请求")
public class AssetPresignDTO {

    @NotBlank(message = "文件名不能为空")
    @Size(max = 255, message = "文件名长度不能超过 255")
    @Schema(description = "文件名", example = "manifest.zip", requiredMode = Schema.RequiredMode.REQUIRED)
    private String fileName;

    @NotNull(message = "文件大小不能为空")
    @Positive(message = "文件大小必须大于 0")
    @Schema(description = "文件大小（字节）", example = "104857600", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long sizeBytes;

    @NotBlank(message = "Content-Type 不能为空")
    @Schema(description = "MIME 类型", example = "application/zip", requiredMode = Schema.RequiredMode.REQUIRED)
    private String contentType;

    @Schema(description = "是否分片上传（大文件）", example = "true")
    private Boolean chunked = false;
}