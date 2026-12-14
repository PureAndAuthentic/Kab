package com.kab.common.api;

import java.util.List;

/**
 * 统一游标分页结果。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.4（统一列表响应结构）、
 * 决策 5/13（禁止 offset 分页，一律游标分页）。
 *
 * @param items      当前页数据
 * @param nextCursor 下一页游标；无更多数据时为 null
 * @param hasMore    是否还有下一页
 * @param <T>        元素类型
 */
public record PageResult<T>(List<T> items, String nextCursor, boolean hasMore) {

    /** 空结果。 */
    public static <T> PageResult<T> empty() {
        return new PageResult<>(List.of(), null, false);
    }

    /**
     * 构造分页结果。
     *
     * @param items      当前页数据
     * @param nextCursor 下一页游标（末页传 null）
     * @param <T>        元素类型
     */
    public static <T> PageResult<T> of(List<T> items, String nextCursor) {
        boolean hasMore = nextCursor != null && !nextCursor.isBlank();
        return new PageResult<>(items == null ? List.of() : items, hasMore ? nextCursor : null, hasMore);
    }
}
