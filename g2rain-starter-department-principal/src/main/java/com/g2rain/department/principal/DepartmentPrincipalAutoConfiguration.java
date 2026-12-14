package com.g2rain.department.principal;

import com.g2rain.department.principal.support.DepartmentPrincipalOpenFeign;
import com.g2rain.department.principal.support.DepartmentPrincipalRestClient;
import com.g2rain.http.HttpServiceAutoConfiguration;
import com.g2rain.http.InternalHttpClients;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 部门 Principal 增强自动配置。
 *
 * <p>引入该 starter 后，会注册 {@link DepartmentPrincipalEnricher}，在登录态构建阶段通过部门服务
 * 查询当前用户的部门路径，并写入 Principal。</p>
 */
@AutoConfiguration(after = HttpServiceAutoConfiguration.class)
@EnableConfigurationProperties(DepartmentPrincipalProperties.class)
@ConditionalOnProperty(prefix = "g2rain.principal.department", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DepartmentPrincipalAutoConfiguration {

    /**
     * Feign 客户端激活配置。
     */
    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = DepartmentPrincipalOpenFeign.class)
    @ConditionalOnClass(name = HttpServiceAutoConfiguration.FEIGN_CLIENT_CLASS)
    public static class FeignActivationConfiguration {

    }

    /**
     * 无 Feign 且有 RestClient starter 时编程注册 HTTP Service 客户端。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingClass(HttpServiceAutoConfiguration.FEIGN_CLIENT_CLASS)
    @ConditionalOnClass(name = HttpServiceAutoConfiguration.REST_CLIENT_CLASS)
    @ConditionalOnBean(InternalHttpClients.class)
    public static class HttpServiceActivationConfiguration {

        @Bean
        DepartmentPrincipalRestClient departmentPrincipalRestClient(InternalHttpClients internalHttpClients,
                                                                    DepartmentPrincipalProperties properties) {
            return internalHttpClients.client(DepartmentPrincipalRestClient.class, properties.baseUrl());
        }
    }

    /**
     * 部门 Principal 增强器。
     *
     * @param client 部门 Principal 增强客户端
     * @return PrincipalEnricher 实现
     */
    @Bean
    @ConditionalOnBean(DepartmentPrincipalClient.class)
    @ConditionalOnMissingBean(DepartmentPrincipalEnricher.class)
    public DepartmentPrincipalEnricher departmentPrincipalEnricher(DepartmentPrincipalClient client) {
        return new DepartmentPrincipalEnricher(client);
    }
}
