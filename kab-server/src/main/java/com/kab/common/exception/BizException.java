package com.kab.common.exception;

import com.kab.common.api.FieldError;
import com.kab.common.enums.ErrorCode;

import java.util.List;

/**
 * 业务异常：由业务层主动抛出，由全局异常处理器翻译为 {@code Result} + 对应 HTTP 状态码。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §4（错误码清单）、docs/rules/API-rules.md §5.1
 * （HTTP 状态码与业务码一致，不得把错误都返回 200）。
 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    /** 附加业务数据（如状态机非法时返回 current/target）。 */
    private final Object data;

    /** 字段级错误明细。 */
    private final List<FieldError> errors;

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage(), null, null);
    }

    public BizException(ErrorCode errorCode, String message) {
        this(errorCode, message, null, null);
    }

    public BizException(ErrorCode errorCode, String message, Object data) {
        this(errorCode, message, data, null);
    }

    public BizException(ErrorCode errorCode, String message, Object data, List<FieldError> errors) {
        super(message == null ? errorCode.getMessage() : message);
        this.errorCode = errorCode;
        this.data = data;
        this.errors = errors;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public Object getData() {
        return data;
    }

    public List<FieldError> getErrors() {
        return errors;
    }
}
