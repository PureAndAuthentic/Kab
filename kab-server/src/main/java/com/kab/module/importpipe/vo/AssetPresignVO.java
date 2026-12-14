package com.kab.module.importpipe.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 资产预签名上传响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 POST /assets/presign
 */
@Data
@Schema(description = "资产预签名上传响应")
public class AssetPresignVO {

    @Schema(description = "资产 ID", example = "1")
    private Long assetId;

    @Schema(description = "对象存储键", example = "import/2026/12/manifest.zip")
    private String objectKey;

    @Schema(description = "单片上传预签名 URL（非分片上传时）")
    private String uploadUrl;

    @Schema(description = "过期时间", example = "2026-12-11T09:00:00Z")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    private OffsetDateTime expiresAt;

    @Schema(description = "分片上传信息（chunked=true 时返回）")
    private MultipartInfo multipart;

    @Data
    @Schema(description = "分片上传信息")
    public static class MultipartInfo {

        @Schema(description = "分片上传 ID")
        private String uploadId;

        @Schema(description = "分片大小（字节）", example = "8388608")
        private Long partSize;

        @Schema(description = "分片预签名 URL 列表（按 partNumber 顺序）")
        private List<PartPresignVO> parts;

        @Data
        @Schema(description = "分片预签名")
        public static class PartPresignVO {

            @Schema(description = "分片编号（1-based）", example = "1")
            private Integer partNumber;

            @Schema(description = "分片预签名 PUT URL")
            private String uploadUrl;
        }
    }
}