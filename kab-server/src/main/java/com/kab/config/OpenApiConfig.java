package com.kab.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 文档配置。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.8（springdoc；安全方案 Bearer JWT；
 * 访问入口 {@code /swagger-ui.html}，仅 dev profile 暴露）与 §4.3 前端契约（OpenAPI → TS 类型）。
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI kabOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Kab 具身智能数据标注平台 API")
                        .version("v1")
                        .description("""
                                统一前缀 /api/v1；响应体为 Result<T>（code/msg/data/traceId/errors）。
                                列表接口统一使用游标分页（cursor + limit，limit 默认 20、最大 100）。
                                认证方式：Authorization: Bearer <accessToken>。
                                """))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME_NAME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("访问令牌（accessToken，2 小时有效）")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}
