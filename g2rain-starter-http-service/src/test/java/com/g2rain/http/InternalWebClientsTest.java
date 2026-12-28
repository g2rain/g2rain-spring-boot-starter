package com.g2rain.http;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.loadbalancer.reactive.DeferringLoadBalancerExchangeFilterFunction;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link InternalWebClients}：每次返回不同 Builder；本模块不注册 {@link WebClient.Builder} Bean。
 *
 * @author alpha
 * @since 2026/12/14
 */
@SpringBootTest(classes = InternalWebClientsTest.TestApp.class,
    properties = {
        "spring.cloud.discovery.client.simple.instances.demo[0].uri=http://localhost:8080"
    })
class InternalWebClientsTest {

    @Autowired(required = false)
    private InternalWebClients internalWebClients;

    @Autowired
    private ConfigurableListableBeanFactory beanFactory;

    @Test
    void webClientReturnsDistinctBuildersWithLoadBalancer() {
        assertThat(internalWebClients).as("InternalWebClients should be registered when LoadBalancer is present")
            .isNotNull();
        WebClient.Builder first = internalWebClients.webClient();
        WebClient.Builder second = internalWebClients.webClient();
        assertThat(first).isNotSameAs(second);
        assertThat(filters(first)).anyMatch(DeferringLoadBalancerExchangeFilterFunction.class::isInstance);
        assertThat(filters(second)).anyMatch(DeferringLoadBalancerExchangeFilterFunction.class::isInstance);
    }

    @Test
    void doesNotRegisterWebClientBuilderBeanFromThisModule() {
        assertThat(beanFactory.containsBean("internalWebClients")).isTrue();
        assertThat(beanFactory.isTypeMatch("internalWebClients", WebClient.Builder.class)).isFalse();
    }

    @SuppressWarnings("unchecked")
    private static List<ExchangeFilterFunction> filters(WebClient.Builder builder) {
        Object value = ReflectionTestUtils.getField(builder, "filters");
        assertThat(value).isInstanceOf(List.class);
        return (List<ExchangeFilterFunction>) value;
    }

    @SpringBootApplication
    static class TestApp {
    }
}
