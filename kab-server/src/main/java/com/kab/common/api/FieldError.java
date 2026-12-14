package com.kab.common.api;

/**
 * 字段级错误明细。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.3（失败示例中的 errors 数组）、
 * docs/rules/API-rules.md §5.4（参数校验错误应指出相关字段及原因）。
 *
 * @param field  出错字段名（JSON 路径，如 {@code user.email}）
 * @param reason 原因说明
 */
public record FieldError(String field, String reason) {
}
