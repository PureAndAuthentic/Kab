package com.kab.common.api;

import com.kab.common.enums.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 统一响应结构单元测试。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3、docs/rules/API-rules.md §4。
 */
class ResultTest {

    @Test
    void 成功响应返回零码与数据() {
        Result<String> result = Result.ok("ok");
        assertEquals(0, result.getCode());
        assertEquals("ok", result.getData());
        assertNotNull(result.getTraceId());
    }

    @Test
    void 参数错误携带字段明细() {
        Result<Void> result = Result.invalid(List.of(new FieldError("name", "长度必须在 1-128 之间")));
        assertEquals(ErrorCode.PARAM_INVALID.getCode(), result.getCode());
        assertEquals(1, result.getErrors().size());
        assertEquals("name", result.getErrors().get(0).field());
    }

    @Test
    void 错误码与HTTP状态码一致() {
        assertEquals(400, ErrorCode.PARAM_INVALID.getHttpStatus().value());
        assertEquals(401, ErrorCode.UNAUTHORIZED.getHttpStatus().value());
        assertEquals(403, ErrorCode.FORBIDDEN.getHttpStatus().value());
        assertEquals(404, ErrorCode.NOT_FOUND.getHttpStatus().value());
        assertEquals(409, ErrorCode.TASK_ALREADY_CLAIMED.getHttpStatus().value());
        assertEquals(429, ErrorCode.RATE_LIMITED.getHttpStatus().value());
        assertEquals(500, ErrorCode.INTERNAL_ERROR.getHttpStatus().value());
    }
}
