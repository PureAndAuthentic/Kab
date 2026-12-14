package com.kab.common.enums;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码枚举（五位数字码，0 = 成功）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.5（码段划分）、§4（错误码清单）、
 * docs/rules/API-rules.md §5.1（HTTP 状态码须与业务码一致，不得全 200）。
 *
 * <p>码段：10000–10999 全局；20000–20999 I2 账号与项目；21000–21999 M1 模板标签；
 * 22000–22999 M2 数据集；23000–23999 M3 导入；24000–24999 M4 任务；25000–25999 M5 标注；
 * 26000–26999 M6 审核质检；27000–27999 M7 导出；28000–28999 M8 版本/实验/回流；
 * 50000–50999 服务端错误。
 */
public enum ErrorCode {

    /* ==================== 全局通用（10000–10999） ==================== */
    SUCCESS(0, "success", HttpStatus.OK),
    PARAM_INVALID(10001, "参数校验失败", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(10002, "未认证或令牌已过期", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(10003, "无权限", HttpStatus.FORBIDDEN),
    NOT_FOUND(10004, "资源不存在", HttpStatus.NOT_FOUND),
    ILLEGAL_STATE_TRANSITION(10005, "状态迁移非法", HttpStatus.CONFLICT),
    DUPLICATE_KEY(10006, "唯一键冲突", HttpStatus.CONFLICT),
    RATE_LIMITED(10007, "触发限流", HttpStatus.TOO_MANY_REQUESTS),
    IDEMPOTENT_REPLAY(10008, "幂等重放", HttpStatus.CONFLICT),

    /* ==================== I2 账号与项目（20000–20999） ==================== */
    BAD_CREDENTIALS(20001, "用户名或密码错误", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_INVALID(20002, "刷新令牌无效", HttpStatus.UNAUTHORIZED),
    NOT_PROJECT_MEMBER(20003, "非目标项目有效成员", HttpStatus.FORBIDDEN),

    /* ==================== M1 模板标签（21000–21999） ==================== */
    CATEGORY_DUPLICATE_NAME(21001, "标签名称重复", HttpStatus.CONFLICT),
    CATEGORY_CIRCULAR_PARENT(21002, "标签父级形成环", HttpStatus.BAD_REQUEST),
    CATEGORY_IN_USE(21003, "标签已被引用，不可删除", HttpStatus.CONFLICT),
    TEMPLATE_SCHEMA_INVALID(21006, "模板导入结构非法", HttpStatus.BAD_REQUEST),
    TEMPLATE_VERSION_PUBLISHED_IMMUTABLE(21007, "模板版本已发布，不可修改", HttpStatus.CONFLICT),
    TEMPLATE_PUBLISH_VALIDATION_FAILED(21008, "模板发布校验失败", HttpStatus.BAD_REQUEST),

    /* ==================== M2 数据集（22000–22999） ==================== */
    DATASET_TEMPLATE_VERSION_INVALID(22001, "模板版本非法", HttpStatus.BAD_REQUEST),
    DATASET_LOCKED(22002, "数据集已锁定", HttpStatus.CONFLICT),
    DATASET_RETRY_NOT_ALLOWED(22004, "非失败状态不可重试", HttpStatus.CONFLICT),

    /* ==================== M3 导入管道（23000–23999） ==================== */
    IMPORT_ETAG_MISSING(23001, "ETag 缺失", HttpStatus.BAD_REQUEST),
    IMPORT_DATASET_NOT_CREATING(23002, "数据集不处于 CREATING 状态", HttpStatus.CONFLICT),
    IMPORT_MANIFEST_MISSING(23003, "manifest 缺失", HttpStatus.NOT_FOUND),
    IMPORT_MANIFEST_INVALID(23004, "manifest 结构非法", HttpStatus.BAD_REQUEST),
    IMPORT_NOT_VALIDATED(23005, "校验未通过，不可提交", HttpStatus.CONFLICT),
    IMPORT_TASK_FINISHED(23006, "任务已结束，不可取消", HttpStatus.CONFLICT),

    /* ==================== M4 任务分发（24000–24999） ==================== */
    TASK_ALREADY_CLAIMED(24002, "任务已被领取", HttpStatus.CONFLICT),
    LEASE_EXPIRED(24003, "租约已失效", HttpStatus.CONFLICT),
    NOT_LEASE_OWNER(24004, "非租约持有者", HttpStatus.CONFLICT),

    /* ==================== M5 标注核心（25000–25999） ==================== */
    SCHEMA_VIOLATION(25001, "标注结果违反模板 Schema", HttpStatus.BAD_REQUEST),

    /* ==================== M6 审核质检（26000–26999） ==================== */
    ALREADY_LOCKED(26002, "任务已被他人锁定", HttpStatus.CONFLICT),
    NOT_LOCK_HOLDER(26003, "非持锁者", HttpStatus.CONFLICT),
    REJECT_REASON_REQUIRED(26004, "驳回原因缺失", HttpStatus.BAD_REQUEST),

    /* ==================== M7 导出下载（27000–27999） ==================== */
    EXPORT_NOT_RETRYABLE(27001, "该状态不可重试", HttpStatus.CONFLICT),
    EXPORT_ARTIFACT_EXPIRED(27004, "导出产物已过期", HttpStatus.CONFLICT),

    /* ==================== M8 版本/实验/回流（28000–28999） ==================== */
    VERSION_IN_USE(28001, "版本被引用，不可删除", HttpStatus.CONFLICT),
    EXPERIMENT_MATRIX_LIMIT(28002, "实验矩阵超出上限", HttpStatus.CONFLICT),
    EXPERIMENT_NO_WARNING_METRIC(28003, "缺少预警指标", HttpStatus.CONFLICT),
    REFLOW_NOT_READY(28004, "回流未就绪", HttpStatus.CONFLICT),

    /* ==================== 服务端错误（50000–50999） ==================== */
    INTERNAL_ERROR(50001, "服务端内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
