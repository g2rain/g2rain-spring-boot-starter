package com.g2rain.web.autoconfigure;

import org.jspecify.annotations.NonNull;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 注入 web-infra 默认配置：preferred JSON mapper 与 Jackson 3 对齐项。
 * <p>
 * 使用 {@code addLast}，业务/本地配置可覆盖。Starter jar 内的 {@code application.yml}
 * 不会合并进业务服务 Environment，故在后处理器阶段补充。
 * </p>
 *
 * @author alpha
 * @since 2026/12/9
 */
public class JsonMapperPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String PROPERTY_SOURCE_NAME = "g2rainWebInfraDefaults";

    private static final String PREFERRED_JSON_MAPPER = "spring.http.converters.preferred-json-mapper";

    private static final String SORT_PROPERTIES_ALPHABETICALLY = "spring.jackson.mapper.sort-properties-alphabetically";

    private static final String FAIL_ON_NULL_FOR_PRIMITIVES = "spring.jackson.deserialization.fail-on-null-for-primitives";

    @Override
    public void postProcessEnvironment(@NonNull ConfigurableEnvironment environment, @NonNull SpringApplication application) {
        if (environment.getPropertySources().contains(PROPERTY_SOURCE_NAME)) {
            return;
        }

        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put(PREFERRED_JSON_MAPPER, "g2rain");
        defaults.put(SORT_PROPERTIES_ALPHABETICALLY, "false");
        defaults.put(FAIL_ON_NULL_FOR_PRIMITIVES, "true");

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
