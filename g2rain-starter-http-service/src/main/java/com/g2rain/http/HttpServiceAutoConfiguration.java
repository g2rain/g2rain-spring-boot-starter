package com.g2rain.http;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientProperties;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor;
import org.springframework.cloud.client.loadbalancer.LoadBalancerRestClientHttpServiceGroupConfigurer;
import org.springframework.cloud.client.loadbalancer.reactive.ReactiveLoadBalancer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.util.ClassUtils;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.reactive.function.client.support.WebClientHttpServiceGroupConfigurer;

/**
 * HTTP Service 分组统一配置与内部协议客户端构建器自动配置。
 *
 * <p>RestClient、WebClient、负载均衡按 classpath 按需启用，互不强制。</p>
 *
 * @author alpha
 * @since 2026/12/14
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration",
    "org.springframework.cloud.client.loadbalancer.LoadBalancerAutoConfiguration"
})
public class HttpServiceAutoConfiguration {

    /**
     * restclient starter 是否存在（{@code RestClientBuilderConfigurer} 全限定名）。
     */
    public static final String REST_CLIENT_CLASS = "org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer";

    /**
     * OpenFeign 是否存在（{@code FeignClient} 全限定名）。
     */
    public static final String FEIGN_CLIENT_CLASS = "org.springframework.cloud.openfeign.FeignClient";

    private static final String DEFERRING_LOAD_BALANCER_INTERCEPTOR = "org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor";

    private static final String DEFERRING_LOAD_BALANCER_EXCHANGE_FILTER_FUNCTION = "org.springframework.cloud.client.loadbalancer.reactive.DeferringLoadBalancerExchangeFilterFunction";

    /**
     * 按类名取 {@link ObjectProvider}：类不在 classpath 时返回始终 {@code null} 的 Provider，避免触发类加载。
     */
    @SuppressWarnings({"rawtypes"})
    static ObjectProvider<?> beanProviderByClassName(ListableBeanFactory beanFactory, String className) {
        ClassLoader classLoader = ClassUtils.getDefaultClassLoader();
        if (!ClassUtils.isPresent(className, classLoader)) {
            return new ObjectProvider() {
                @Override
                public Object getObject() throws BeansException {
                    throw new NoSuchBeanDefinitionException(className);
                }

                @Override
                public @Nullable Object getIfAvailable() throws BeansException {
                    return null;
                }

                @Override
                public @Nullable Object getIfUnique() throws BeansException {
                    return null;
                }
            };
        }
        return beanFactory.getBeanProvider(ClassUtils.resolveClassName(className, classLoader));
    }

    /**
     * RestClient 契约分组与协议构建器：classpath 有 restclient starter 时启用。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = REST_CLIENT_CLASS)
    static class RestClientHttpServiceConfiguration {

        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        RestClientHttpServiceGroupConfigurer restClientHttpServiceGroupConfigurer(@Value("${g2rain.http.service.query-depth:3}") int queryDepth) {
            QueryObjectArgumentResolver queryResolver = new QueryObjectArgumentResolver(queryDepth);
            return groups -> {
                groups.forEachClient((_, client) -> client
                    .requestInterceptor(new PrincipalHeaderInterceptor())
                    .requestInterceptor(new RequestLogInterceptor()));
                groups.forEachProxyFactory((_, factory) -> factory
                    .exchangeAdapterDecorator(ResultFailureDecorator::new)
                    .customArgumentResolver(queryResolver));
            };
        }

        @Bean
        InternalHttpClients internalHttpClients(RestClientBuilderConfigurer restClientBuilderConfigurer,
                                                ListableBeanFactory beanFactory,
                                                ConfigurableBeanFactory configurableBeanFactory,
                                                @Value("${g2rain.http.service.query-depth:3}") int queryDepth) {
            return new InternalHttpClients(
                restClientBuilderConfigurer,
                beanProviderByClassName(beanFactory, DEFERRING_LOAD_BALANCER_INTERCEPTOR),
                configurableBeanFactory,
                new QueryObjectArgumentResolver(queryDepth));
        }
    }

    /**
     * WebClient 契约分组与协议构建器：classpath 有 WebClient 时启用。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.web.reactive.function.client.WebClient")
    static class WebClientHttpServiceConfiguration {

        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        WebClientHttpServiceGroupConfigurer webClientHttpServiceGroupConfigurer(@Value("${g2rain.http.service.query-depth:3}") int queryDepth) {
            QueryObjectArgumentResolver queryResolver = new QueryObjectArgumentResolver(queryDepth);
            return groups -> {
                groups.forEachClient((_, client) -> client.filter(InternalWebClients.requestLogFilter()));
                groups.forEachProxyFactory((_, factory) -> factory
                    .exchangeAdapterDecorator(ReactorResultFailureDecorator::new)
                    .customArgumentResolver(queryResolver));
            };
        }

        @Bean
        InternalWebClients internalWebClients(ObjectProvider<WebClientCustomizer> webClientCustomizers, ListableBeanFactory beanFactory) {
            return new InternalWebClients(webClientCustomizers, beanProviderByClassName(beanFactory, DEFERRING_LOAD_BALANCER_EXCHANGE_FILTER_FUNCTION));
        }
    }

    /**
     * 补注册 Spring Cloud 的 RestClient HTTP Service 负载均衡分组配置器。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
        "org.springframework.cloud.client.loadbalancer.LoadBalancerRestClientHttpServiceGroupConfigurer",
        REST_CLIENT_CLASS
    })
    static class LoadBalancerRestClientHttpServiceGroupConfiguration {

        /**
         * Spring Cloud 5.1.0 中该配置器所在的自动配置排在 {@code HttpServiceClientPropertiesAutoConfiguration}
         * 之前，条件不满足而未注册，此处补注册；官方修复后，官方注册的那份优先，本处不生效。
         */
        @Bean
        @ConditionalOnBean({HttpServiceClientProperties.class, ReactiveLoadBalancer.Factory.class})
        @ConditionalOnMissingBean(LoadBalancerRestClientHttpServiceGroupConfigurer.class)
        LoadBalancerRestClientHttpServiceGroupConfigurer loadBalancerRestClientHttpServiceGroupConfigurer(
            ObjectProvider<DeferringLoadBalancerInterceptor> loadBalancerInterceptorProvider,
            HttpServiceClientProperties properties) {
            return new LoadBalancerRestClientHttpServiceGroupConfigurer(loadBalancerInterceptorProvider, properties);
        }
    }
}
