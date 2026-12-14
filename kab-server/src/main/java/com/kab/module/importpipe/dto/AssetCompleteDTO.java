package com.kab.module.importpipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 资产上传完成登记请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /assets
 */
@Data
@Schema(description = "资产上传完成登记请求")
public class AssetCompleteDTO {

    @NotNull(message = "资产 ID 不能为空")
    @Schema(description = "资产 ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long assetId;

    @Schema(description = "单片上传 ETag")
    private String etag;

    @Schema(description = "分片上传的 ETag 列表（按 partNumber 顺序）")
    private List<String> partsEtags;
}