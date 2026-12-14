package com.kab.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Web 层配置：静态资源托管 + SPA fallback。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 E（Spring Boot 静态托管前端 SPA，
 * 保持 5 容器拓扑，运行期无 Nginx）。
 *
 * <p>SPA fallback 规则：找不到的、无扩展名的路径回落到 {@code index.html}（前端路由）；
 * 但 {@code /api/**}、{@code /v3/**}、{@code /actuator/**} 等后端路径不回落，
 * 以免把 404 伪装成 200（API-rules §4.5：不得把所有错误都返回 HTTP 200）。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /** 静态资源位置（容器内为 /app/static，开发态为前端 dev server） */
    @Value("${kab.web.static-locations:classpath:/static/}")
    private String[] staticLocations;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations(staticLocations)
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        if (isBackendPath(resourcePath)) {
                            return null;
                        }
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }
                        // 带扩展名的资源不存在 -> 真实的 404，不做 SPA 回落
                        if (resourcePath.contains(".")) {
                            return null;
                        }
                        Resource index = location.createRelative("index.html");
                        return index.exists() && index.isReadable() ? index : null;
                    }
                });
    }

    private boolean isBackendPath(String resourcePath) {
        return resourcePath.startsWith("api/")
                || resourcePath.startsWith("v3/")
                || resourcePath.startsWith("actuator/")
                || resourcePath.startsWith("swagger-ui")
                || resourcePath.startsWith("swagger-resources/")
                || resourcePath.startsWith("webjars/");
    }
}