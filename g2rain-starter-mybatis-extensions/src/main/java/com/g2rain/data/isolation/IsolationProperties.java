package com.g2rain.data.isolation;

import com.g2rain.http.InternalHttpClients;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>数据隔离 SQL 处理器配置类，用于绑定 Spring Boot 配置属性。</p>
 * <p>配置前缀为 {@code g2rain.data.isolation}。</p>
 * <p>使用示例：</p>
 * <pre>{@code
 * @Autowired
 * private IsolationProperties properties;
 *
 * boolean enabled = properties.isEnabled();
 * }</pre>
 *
 * @author alpha
 * @since 2025/10/13
 */
@Data
@ConfigurationProperties(prefix = "g2rain.data.isolation")
public class IsolationProperties {

    /**
     * <p>是否启用数据隔离拦截。</p>
     * <p>{@code true} 表示启用，{@code false} 表示禁用。</p>
     */
    private boolean enabled = true;


    /**
     * 目标微服务的名称（Feign 与 HTTP Service 实现共用）。
     * 对应占位符：${g2rain.data.isolation.service-name}
     */
    private String serviceName = "g2rain-basis";

    /**
     * 目标微服务的绝对 URL（Feign 与 HTTP Service 实现共用；非空时覆盖 service-name）。
     * 对应占位符：${g2rain.data.isolation.service-url}
     */
    private String serviceUrl = "";

    /**
     * 接口的基础路径（Feign 与 HTTP Service 实现共用）。
     * 对应占位符：${g2rain.data.isolation.service-path}
     */
    private String servicePath = "organ";

    /**
     * 具体检查层级关系的业务路径（Feign 与 HTTP Service 实现共用）。
     * 对应占位符：${g2rain.data.isolation.path-business}
     */
    private String pathBusiness = "/hierarchy/exists";

    /**
     * 权限策略服务名（Feign 与 HTTP Service 实现共用）。
     */
    private String policyServiceName = "g2rain-department";

    /**
     * 权限策略服务直连 URL（Feign 与 HTTP Service 实现共用；非空时覆盖 policy-service-name）。
     */
    private String policyServiceUrl = "";

    /**
     * 权限策略接口基础路径（Feign 与 HTTP Service 实现共用）。
     */
    private String policyServicePath = "data_permission_meta";

    /**
     * 权限策略解析路径（Feign 与 HTTP Service 实现共用）。
     */
    private String policyResolvePath = "/policy_resolve";

    /**
     * 机构层级客户端出站根地址：{@code service-url} 非空用它，否则 {@code http://} + {@code service-name}，再拼 {@code service-path}。
     *
     * @return 出站根地址
     */
    public String baseUrl() {
        return InternalHttpClients.baseUrl(serviceUrl, serviceName, servicePath);
    }

    /**
     * 权限策略客户端出站根地址：{@code policy-service-url} 非空用它，否则 {@code http://} + {@code policy-service-name}，再拼 {@code policy-service-path}。
     *
     * @return 出站根地址
     */
    public String policyBaseUrl() {
        return InternalHttpClients.baseUrl(policyServiceUrl, policyServiceName, policyServicePath);
    }
}
