package com.g2rain.web.autoconfigure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * J1 第 2 项 / J2 第 7 项：Spring Boot 注入的 {@link JsonMapper} 默认行为。
 */
@DisplayName("Spring Boot Jackson 默认值行为验证")
class SpringBootJacksonBehaviorTest {

    /**
     * 与 common {@code Jackson3BehaviorTest.SampleDto} 同结构：字段非字母序，含 LocalDateTime / Date / int。
     */
    static final class SampleDto {
        public String zeta;
        public LocalDateTime when;
        public Date epoch;
        public int mid;
        public String alpha;

        SampleDto() {
        }

        SampleDto(String zeta, LocalDateTime when, Date epoch, int mid, String alpha) {
            this.zeta = zeta;
            this.when = when;
            this.epoch = epoch;
            this.mid = mid;
            this.alpha = alpha;
        }
    }

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
        .withInitializer(context -> new JsonMapperPostProcessor()
            .postProcessEnvironment(context.getEnvironment(), new SpringApplication()));

    /**
     * 观察结果（J2）：
     * <ul>
     *     <li>{@link JsonMapperPostProcessor} 注入
     *     {@code sort-properties-alphabetically=false}、
     *     {@code fail-on-null-for-primitives=true}（及 preferred-json-mapper）。</li>
     *     <li>字段按声明顺序：zeta → when → epoch → mid → alpha。</li>
     *     <li>{@code LocalDateTime} ISO 本地；{@code Date} ISO-8601 UTC。</li>
     *     <li>JSON 中 {@code int} 为 {@code null} 时抛 {@link MismatchedInputException}。</li>
     * </ul>
     */
    @Test
    @DisplayName("2. Spring Boot JsonMapper：声明序 / 日期 / null→int；spring.jackson 默认项")
    void defaultsOfSpringBootJsonMapper() {
        contextRunner.run(context -> {
            Environment environment = context.getEnvironment();
            List<String> springJacksonKeys = new ArrayList<>();
            for (PropertySource<?> propertySource : ((org.springframework.core.env.AbstractEnvironment) environment).getPropertySources()) {
                if (propertySource instanceof EnumerablePropertySource<?> enumerable) {
                    for (String name : enumerable.getPropertyNames()) {
                        if (name.startsWith("spring.jackson")) {
                            springJacksonKeys.add(name + "=" + enumerable.getProperty(name));
                        }
                    }
                }
            }
            assertThat(springJacksonKeys).contains(
                "spring.jackson.mapper.sort-properties-alphabetically=false",
                "spring.jackson.deserialization.fail-on-null-for-primitives=true"
            );

            JsonMapper mapper = context.getBean(JsonMapper.class);
            Instant instant = Instant.parse("2025-09-26T07:30:45Z");
            SampleDto dto = new SampleDto(
                "z",
                LocalDateTime.of(2025, 9, 26, 15, 30, 45),
                Date.from(instant),
                7,
                "a"
            );

            assertEquals(
                "{\"zeta\":\"z\",\"when\":\"2025-09-26T15:30:45\",\"epoch\":\"2025-09-26T07:30:45.000Z\",\"mid\":7,\"alpha\":\"a\"}",
                mapper.writeValueAsString(dto)
            );

            MismatchedInputException ex = assertThrows(
                MismatchedInputException.class,
                () -> mapper.readValue("{\"mid\":null,\"zeta\":\"z\",\"alpha\":\"a\"}", SampleDto.class)
            );
            assertTrue(ex.getMessage().contains("FAIL_ON_NULL_FOR_PRIMITIVES"));
        });
    }
}
