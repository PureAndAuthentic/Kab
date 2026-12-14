package com.kab.common.exception;

import com.kab.common.api.FieldError;
import com.kab.common.api.Result;
import com.kab.common.enums.ErrorCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * 全局异常处理器：把各类异常翻译为统一 {@code Result<T>} 与对应 HTTP 状态码。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3（HTTP 状态码与 code 的对应表，
 * 禁止全 200）、docs/rules/API-rules.md §4.5、§5.1、§5.4。
 *
 * <p>注意：500 响应不泄露内部实现细节（API-rules §5.3），详细堆栈只写服务端日志。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常。 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Object>> handleBiz(BizException e) {
        if (e.getErrorCode().getHttpStatus().is5xxServerError()) {
            log.error("业务异常[{}]: {}", e.getErrorCode().getCode(), e.getMessage(), e);
        } else {
            log.warn("业务异常[{}]: {}", e.getErrorCode().getCode(), e.getMessage());
        }
        Result<Object> result = new Result<>(e.getErrorCode().getCode(), e.getMessage(), e.getData(), e.getErrors());
        return ResponseEntity.status(e.getErrorCode().getHttpStatus()).body(result);
    }

    /** @RequestBody 上的 @Valid 校验失败。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Object>> handleBodyValidation(MethodArgumentNotValidException e) {
        return invalid(toFieldErrors(e.getBindingResult().getFieldErrors()));
    }

    /** 查询参数 / 表单对象绑定校验失败。 */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Object>> handleBind(BindException e) {
        return invalid(toFieldErrors(e.getBindingResult().getFieldErrors()));
    }

    /** 方法参数上的约束校验失败（@Validated + @Min/@Max 等）。 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Object>> handleConstraint(ConstraintViolationException e) {
        List<FieldError> errors = new ArrayList<>();
        for (ConstraintViolation<?> v : e.getConstraintViolations()) {
            String path = v.getPropertyPath() == null ? "" : v.getPropertyPath().toString();
            int idx = path.lastIndexOf('.');
            errors.add(new FieldError(idx >= 0 ? path.substring(idx + 1) : path, v.getMessage()));
        }
        return invalid(errors);
    }

    /** 请求体不可读（JSON 语法错误、类型不匹配等）。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Object>> handleUnreadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return invalid(List.of(new FieldError("body", "请求体格式非法")));
    }

    /** 缺少必填参数。 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Object>> handleMissingParam(MissingServletRequestParameterException e) {
        return invalid(List.of(new FieldError(e.getParameterName(), "缺少必填参数")));
    }

    /** 参数类型不匹配。 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return invalid(List.of(new FieldError(e.getName(), "参数类型不匹配")));
    }

    /** 请求方法不支持（HTTP 405）。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(Result.error(ErrorCode.PARAM_INVALID, "不支持的请求方法：" + e.getMethod()));
    }

    /** 静态资源不存在（404）。 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Object>> handleNoResource(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Result.error(ErrorCode.NOT_FOUND, "资源不存在"));
    }

    /** 唯一键冲突（DB UNIQUE，API-rules §4.4）。 */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Result<Object>> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一键冲突: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(ErrorCode.DUPLICATE_KEY.getHttpStatus())
                .body(Result.error(ErrorCode.DUPLICATE_KEY, "唯一键冲突"));
    }

    /** 其它数据完整性约束冲突。 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Result<Object>> handleIntegrity(DataIntegrityViolationException e) {
        log.warn("数据完整性约束冲突: {}", e.getMostSpecificCause().getMessage());
        return invalid(List.of(new FieldError("body", "数据不满足约束条件")));
    }

    /** 无权限。 */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Object>> handleAccessDenied(AccessDeniedException e) {
        return ResponseEntity.status(ErrorCode.FORBIDDEN.getHttpStatus())
                .body(Result.error(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.getMessage()));
    }

    /** 认证失败。 */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Result<Object>> handleAuthentication(AuthenticationException e) {
        return ResponseEntity.status(ErrorCode.UNAUTHORIZED.getHttpStatus())
                .body(Result.error(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMessage()));
    }

    /** 兜底：服务端内部错误。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Object>> handleOther(Exception e) {
        log.error("未捕获异常", e);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.getHttpStatus())
                .body(Result.error(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getMessage()));
    }

    private ResponseEntity<Result<Object>> invalid(List<FieldError> errors) {
        Result<Object> result = new Result<>(ErrorCode.PARAM_INVALID.getCode(),
                ErrorCode.PARAM_INVALID.getMessage(), null, errors);
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus()).body(result);
    }

    private List<FieldError> toFieldErrors(List<org.springframework.validation.FieldError> fieldErrors) {
        List<FieldError> errors = new ArrayList<>();
        for (org.springframework.validation.FieldError fe : fieldErrors) {
            errors.add(new FieldError(fe.getField(), fe.getDefaultMessage() == null ? "参数非法" : fe.getDefaultMessage()));
        }
        return errors;
    }
}
