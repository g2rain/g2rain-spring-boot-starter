package com.g2rain.identity;


import com.g2rain.common.id.IdGenerator;
import com.g2rain.http.HttpServiceAutoConfiguration;
import com.g2rain.http.InternalHttpClients;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author alpha
 * @since 2025/12/30
 */
@AutoConfiguration(after = HttpServiceAutoConfiguration.class)
@EnableConfigurationProperties(IdGeneratorProperties.class)
public class IdGeneratorAutoConfiguration {

    @Bean
    @ConditionalOnBean(IdGeneratorClient.class)
    @ConditionalOnMissingBean
    public IdGenerator idGenerator(IdGeneratorClient idGeneratorClient) {
        return new IdGeneratorImpl(idGeneratorClient);
    }

    /**
     * 类路径有 OpenFeign 时启用 Feign 客户端。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = HttpServiceAutoConfiguration.FEIGN_CLIENT_CLASS)
    @EnableFeignClients(clients = IdGeneratorOpenFeign.class)
    static class FeignConfiguration {

    }

    /**
     * 无 OpenFeign 且有 RestClient starter 时编程注册 HTTP Service 客户端。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingClass(HttpServiceAutoConfiguration.FEIGN_CLIENT_CLASS)
    @ConditionalOnClass(name = HttpServiceAutoConfiguration.REST_CLIENT_CLASS)
    @ConditionalOnBean(InternalHttpClients.class)
    static class HttpServiceConfiguration {

        @Bean
        IdGeneratorRestClient idGeneratorRestClient(InternalHttpClients internalHttpClients, IdGeneratorProperties properties) {
            return internalHttpClients.client(IdGeneratorRestClient.class, properties.baseUrl());
        }
    }
}
