package com.g2rain.identity;


import com.g2rain.http.InternalHttpClients;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 *
 * @author alpha
 * @since 2025/12/30
 */
@Data
@ConfigurationProperties(prefix = "g2rain.id.generator")
public class IdGeneratorProperties {

    /**
     * 目标微服务名称（Feign 与 HTTP Service 实现共用）
     */
    private String serviceName = "g2rain-infra";

    /**
     * 目标微服务绝对地址（Feign 与 HTTP Service 实现共用；非空时覆盖 service-name）
     */
    private String serviceUrl = "";

    /**
     * 接口基础路径（Feign 与 HTTP Service 实现共用）
     */
    private String servicePath = "g2rain_raindrop";

    /**
     * 雪花 ID 路径（Feign 与 HTTP Service 实现共用）
     */
    @SuppressWarnings({"S10755"})
    private String pathSnowflake = "/snowflake";

    /**
     * Segment ID 路径（Feign 与 HTTP Service 实现共用）
     */
    @SuppressWarnings({"S10755"})
    private String pathBusiness = "/business";

    /**
     * Feign 与 HTTP Service 共用的出站根地址：{@code service-url} 非空用它，否则 {@code http://} + {@code service-name}，再拼 {@code service-path}。
     *
     * @return 出站根地址
     */
    public String baseUrl() {
        return InternalHttpClients.baseUrl(serviceUrl, serviceName, servicePath);
    }
}
