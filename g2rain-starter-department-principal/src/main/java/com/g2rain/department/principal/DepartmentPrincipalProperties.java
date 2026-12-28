package com.g2rain.department.principal;

import com.g2rain.http.InternalHttpClients;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 部门 Principal 增强配置。
 */
@Data
@ConfigurationProperties(prefix = "g2rain.principal.department")
public class DepartmentPrincipalProperties {

    /**
     * 是否启用部门 Principal 增强。
     */
    private boolean enabled = true;

    /**
     * 目标微服务名称（Feign 与 HTTP Service 实现共用）。
     */
    private String serviceName = "g2rain-department";

    /**
     * 目标微服务绝对地址（Feign 与 HTTP Service 实现共用；非空时覆盖 service-name）。
     */
    private String serviceUrl = "";

    /**
     * 接口基础路径（Feign 与 HTTP Service 实现共用）。
     */
    private String servicePath = "department_user_relation";

    /**
     * Principal 增强信息接口路径（Feign 与 HTTP Service 实现共用）。
     */
    private String pathBusiness = "/principal_enrichment";

    /**
     * Feign 与 HTTP Service 共用的出站根地址：{@code service-url} 非空用它，否则 {@code http://} + {@code service-name}，再拼 {@code service-path}。
     *
     * @return 出站根地址
     */
    public String baseUrl() {
        return InternalHttpClients.baseUrl(serviceUrl, serviceName, servicePath);
    }
}
