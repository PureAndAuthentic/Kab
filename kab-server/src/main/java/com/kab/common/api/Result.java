package com.kab.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.kab.common.enums.ErrorCode;
import com.kab.common.util.TraceIdHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

/**
 * 统一响应结构 {@code Result<T>}。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3（统一响应结构 + HTTP 状态码映射）、
 * docs/rules/API-rules.md §4（统一成功/失败响应结构）、§5（HTTP 状态码与业务错误码不得矛盾）。
 *
 * <p>约定：{@code code=0} 表示成功；失败时 {@code data=null}；{@code traceId} 恒返回用于日志检索；
 * 参数级错误通过 {@code errors[]} 指出字段与原因（API-rules §5.4）。
 *
 * @param <T> 业务数据类型
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Result<T> {

    /** 业务码，0 = 成功（04 文档 §1.5） */
    private int code;

    /** 提示信息 */
    private String msg;

    /** 业务数据，失败时为 null */
    private T data;

    /** 链路追踪 ID，与 MDC 中的 traceId 一致 */
    private String traceId;

    /** 字段级错误明细，仅参数校验失败时返回 */
    private List<FieldError> errors;

    public Result() {
        this.traceId = TraceIdHolder.current();
    }

    public Result(int code, String msg, T data, List<FieldError> errors) {
        this.code = code;
        this.msg = msg;
        this.data = data;
        this.errors = (errors == null || errors.isEmpty()) ? null : errors;
        this.traceId = TraceIdHolder.current();
    }

    /** 成功（HTTP 200）。 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data, null);
    }

    /** 成功（HTTP 200，无数据体）。 */
    public static Result<Void> ok() {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), null, null);
    }

    /** 创建成功（HTTP 201），用于 POST 创建类资源（API-rules §2.3 / §5.1）。 */
    public static <T> ResponseEntity<Result<T>> created(T data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ok(data));
    }

    /** 按错误码构造失败响应。 */
    public static <T> Result<T> error(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null, null);
    }

    /** 按错误码构造失败响应并携带业务数据（如状态机迁移非法时返回 current/target）。 */
    public static <T> Result<T> error(ErrorCode errorCode, String message, T data) {
        return new Result<>(errorCode.getCode(), message, data, null);
    }

    /** 参数校验失败（HTTP 400），携带字段级错误明细。 */
    public static <T> Result<T> invalid(List<FieldError> errors) {
        return new Result<>(ErrorCode.PARAM_INVALID.getCode(), ErrorCode.PARAM_INVALID.getMessage(), null, errors);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public List<FieldError> getErrors() {
        return errors;
    }

    public void setErrors(List<FieldError> errors) {
        this.errors = errors;
    }
}
