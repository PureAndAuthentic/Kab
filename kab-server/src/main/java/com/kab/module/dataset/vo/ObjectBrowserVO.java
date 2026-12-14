package com.kab.module.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 对象存储浏览器响应 VO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.4 datasets/{id}/objects 接口
 */
@Data
@Schema(description = "对象存储浏览器分页响应")
public class ObjectBrowserVO {

    @Schema(description = "对象列表")
    private List<ObjectItemVO> items;

    @Schema(description = "下一页游标（lastKey）")
    private String nextCursor;

    @Schema(description = "是否还有更多")
    private Boolean hasMore;

    @Data
    @Schema(description = "对象项")
    public static class ObjectItemVO {

        @Schema(description = "对象键名", example = "episodes/ep_001/video.mp4")
        private String key;

        @Schema(description = "对象大小（字节）", example = "10485760")
        private Long size;

        @Schema(description = "最后修改时间", example = "2026-12-11T08:00:00Z")
        private OffsetDateTime lastModified;

        @Schema(description = "ETag", example = "\"d41d8cd98f00b204e9800998ecf8427e\"")
        private String etag;
    }
}