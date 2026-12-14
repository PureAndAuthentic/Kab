package com.kab.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Jackson 时间序列化约定：DB 中的 DATETIME 统一按 UTC 存储与传输。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §1.6（时间格式 {@code 2026-12-11T08:00:00Z}，
 * ISO-8601 UTC）、docs/rules/database-rules.md §3.5（统一时区策略，UTC 存储并在展示层转换）。
 *
 * <p>实现：{@link LocalDateTime} 和 {@link OffsetDateTime} 一律以 {@code ...Z} 后缀输出；
 * 解析时接受带偏移与不带偏移两种写法，不带偏移时按 UTC 解释。
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter OUTPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public Jackson2ObjectMapperBuilderCustomizer utcTimeCustomizer() {
        System.out.println("=== Jackson2ObjectMapperBuilderCustomizer called ===");
        return builder -> {
            System.out.println("Configuring Jackson2ObjectMapperBuilder");
            JavaTimeModule module = new JavaTimeModule();
            module.addSerializer(LocalDateTime.class, new LocalDateTimeUtcSerializer());
            module.addDeserializer(LocalDateTime.class, new LocalDateTimeUtcDeserializer());
            module.addSerializer(OffsetDateTime.class, new OffsetDateTimeUtcSerializer());
            module.addDeserializer(OffsetDateTime.class, new OffsetDateTimeUtcDeserializer());
            builder.modules(module);
            builder.timeZone(java.util.TimeZone.getTimeZone("UTC"));
            System.out.println("Registered JavaTimeModule with custom serializers/deserializers");
        };
    }

    @Bean
    public org.springframework.beans.factory.SmartInitializingSingleton registerJavaTimeModule(RequestMappingHandlerAdapter adapter) {
        System.out.println("=== registerJavaTimeModule bean created ===");
        return () -> {
            System.out.println("=== SmartInitializingSingleton: Registering JavaTimeModule on all ObjectMappers ===");
            JavaTimeModule module = new JavaTimeModule();
            module.addSerializer(LocalDateTime.class, new LocalDateTimeUtcSerializer());
            module.addDeserializer(LocalDateTime.class, new LocalDateTimeUtcDeserializer());
            module.addSerializer(OffsetDateTime.class, new OffsetDateTimeUtcSerializer());
            module.addDeserializer(OffsetDateTime.class, new OffsetDateTimeUtcDeserializer());

            List<HttpMessageConverter<?>> converters = adapter.getMessageConverters();

            System.out.println("Found " + converters.size() + " message converters");
            for (HttpMessageConverter<?> converter : converters) {
                System.out.println("  Converter: " + converter.getClass().getName());
                if (converter instanceof MappingJackson2HttpMessageConverter) {
                    MappingJackson2HttpMessageConverter jacksonConverter = (MappingJackson2HttpMessageConverter) converter;
                    ObjectMapper objectMapper = jacksonConverter.getObjectMapper();
                    objectMapper.registerModule(module);
                    objectMapper.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                    System.out.println("Registered JavaTimeModule on converter: " + converter.getClass().getName() +
                            ", modules: " + objectMapper.getRegisteredModuleIds());

                    // Test serialization
                    try {
                        com.kab.module.importpipe.vo.AssetPresignVO testVO = new com.kab.module.importpipe.vo.AssetPresignVO();
                        testVO.setExpiresAt(java.time.OffsetDateTime.now());
                        String json = objectMapper.writeValueAsString(testVO);
                        System.out.println("Test serialization successful: " + json);
                    } catch (Exception e) {
                        System.out.println("Test serialization FAILED: " + e.getMessage());
                        e.printStackTrace();
                    }
                }
            }
        };
    }

    /** 输出 {@code yyyy-MM-dd'T'HH:mm:ss'Z'}。 */
    static class LocalDateTimeUtcSerializer extends JsonSerializer<LocalDateTime> {
        @Override
        public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            gen.writeString(OUTPUT.format(value));
        }
    }

    /** 解析 ISO-8601（带 Z 或带偏移均可）；无偏移按 UTC 处理。 */
    static class LocalDateTimeUtcDeserializer extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
            String text = p.getText().trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                if (text.endsWith("Z") || text.contains("+") || text.lastIndexOf('-') > 10) {
                    return OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
                }
                return LocalDateTime.parse(text);
            } catch (Exception e) {
                throw new IOException("非法的时间格式：" + text, e);
            }
        }
    }

    /** OffsetDateTime 输出 {@code yyyy-MM-dd'T'HH:mm:ss'Z'}。 */
    static class OffsetDateTimeUtcSerializer extends JsonSerializer<OffsetDateTime> {
        @Override
        public void serialize(OffsetDateTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            gen.writeString(OUTPUT.format(value.withOffsetSameInstant(ZoneOffset.UTC)));
        }
    }

    /** OffsetDateTime 解析 ISO-8601（带 Z 或带偏移均可）；无偏移按 UTC 处理。 */
    static class OffsetDateTimeUtcDeserializer extends JsonDeserializer<OffsetDateTime> {
        @Override
        public OffsetDateTime deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
            String text = p.getText().trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                if (text.endsWith("Z") || text.contains("+") || text.lastIndexOf('-') > 10) {
                    return OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC);
                }
                return LocalDateTime.parse(text).atOffset(ZoneOffset.UTC);
            } catch (Exception e) {
                throw new IOException("非法的时间格式：" + text, e);
            }
        }
    }
}
