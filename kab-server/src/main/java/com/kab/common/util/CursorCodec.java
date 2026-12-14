package com.kab.common.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 不透明游标编解码器。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.4（cursor 为不透明游标 = 排序键 base64，
 * 禁止 offset 分页）、决策 5/13（列表排序固定并与 DB 索引对齐）。
 *
 * <p>游标内容 = 排序键取值 + 主键 id 的 JSON 序列化后 base64 编码。解码时只接受标量值，
 * 避免调用方把任意 JSON 注入 SQL（值最终仍以绑定参数传入）。
 */
public final class CursorCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private CursorCodec() {
    }

    /**
     * 编码游标。
     *
     * @param sortKeys 排序键取值（如 {@code priority=P1}、{@code waiting_since=...}），按排序顺序排列
     * @param id       列表主键（作为最终 tie-breaker）
     * @return base64 游标字符串
     */
    public static String encode(Map<String, Object> sortKeys, Long id) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (sortKeys != null) {
            payload.putAll(sortKeys);
        }
        payload.put("id", id);
        try {
            byte[] json = MAPPER.writeValueAsBytes(payload);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(json);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "游标编码失败");
        }
    }

    /**
     * 解码游标。
     *
     * @param cursor base64 游标字符串，可为空（表示首页）
     * @return 排序键取值 + id；空游标返回 null
     */
    public static Cursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            byte[] json = Base64.getUrlDecoder().decode(cursor.getBytes(StandardCharsets.UTF_8));
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = MAPPER.readValue(json, Map.class);
            Long id = payload.get("id") instanceof Number n ? n.longValue() : null;
            Map<String, Object> sortKeys = new LinkedHashMap<>(payload);
            sortKeys.remove("id");
            for (Object v : sortKeys.values()) {
                if (!(v instanceof String || v instanceof Number || v instanceof Boolean)) {
                    throw new IllegalStateException("游标内容非法");
                }
            }
            if (id == null) {
                throw new IllegalStateException("游标缺少 id");
            }
            return new Cursor(sortKeys, id);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "游标格式非法");
        }
    }

    /**
     * 解码后的游标。
     *
     * @param sortKeys 排序键取值
     * @param id       主键
     */
    public record Cursor(Map<String, Object> sortKeys, Long id) {
    }
}
