package com.kab.common.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 列表接口统一分页参数（游标分页）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.4（cursor/limit 统一请求参数，默认 20、上限 100）、
 * docs/rules/API-rules.md §3（服务端必须校验所有客户端输入）。
 *
 * <p>注意：<b>没有 offset 参数</b>——决策 5/13 明确禁止 {@code LIMIT offset} 分页。
 */
public class PageQuery {

    /** 不透明游标（排序键 base64），空表示首页 */
    private String cursor;

    /** 每页大小，默认 20，最大 100 */
    @Min(value = 1, message = "limit 最小为 1")
    @Max(value = 100, message = "limit 最大为 100")
    private Integer limit = 20;

    public String getCursor() {
        return cursor;
    }

    public void setCursor(String cursor) {
        this.cursor = cursor;
    }

    public Integer getLimit() {
        return limit;
    }

    public void setLimit(Integer limit) {
        this.limit = limit;
    }

    /** 实际生效的每页大小（未传时取默认 20）。 */
    public int effectiveLimit() {
        return limit == null ? 20 : limit;
    }
}
