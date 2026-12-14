package com.kab.common.util;

import com.kab.common.exception.BizException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 游标编解码单元测试。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.4（不透明游标 = 排序键 base64）。
 */
class CursorCodecTest {

    @Test
    void 空游标解码为null() {
        assertNull(CursorCodec.decode(null));
        assertNull(CursorCodec.decode("  "));
    }

    @Test
    void 编解码后可还原排序键与主键() {
        Map<String, Object> sortKeys = new LinkedHashMap<>();
        sortKeys.put("priority", "P1");
        sortKeys.put("waiting_since", "2026-12-11T08:00:00Z");

        String encoded = CursorCodec.encode(sortKeys, 1234L);
        CursorCodec.Cursor decoded = CursorCodec.decode(encoded);

        assertEquals(1234L, decoded.id());
        assertEquals("P1", decoded.sortKeys().get("priority"));
        assertEquals("2026-12-11T08:00:00Z", decoded.sortKeys().get("waiting_since"));
    }

    @Test
    void 非法游标抛出参数错误() {
        assertThrows(BizException.class, () -> CursorCodec.decode("not-a-cursor"));
    }
}
