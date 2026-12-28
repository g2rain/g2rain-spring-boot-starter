package com.g2rain.http;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.client.loadbalancer.BlockingLoadBalancerInterceptor;
import org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor;
import org.springframework.cloud.client.loadbalancer.LoadBalancerRestClientHttpServiceGroupConfigurer;
import org.springframework.cloud.client.loadbalancer.reactive.DeferringLoadBalancerExchangeFilterFunction;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * RestClient / WebClient / LoadBalancer 按需启用：缺一类时上下文仍可启动且只注册对应能力。
 *
 * @author alpha
 * @since 2026/12/14
 */
class OptionalDependencyTest {

    @SuppressWarnings("unchecked")
    private ApplicationContextRunner withLoadBalancerBeans(ApplicationContextRunner runner) {
        return runner
            .withBean(DeferringLoadBalancerInterceptor.class,
                () -> new DeferringLoadBalancerInterceptor(mock(ObjectProvider.class)))
            .withBean(DeferringLoadBalancerExchangeFilterFunction.class,
                () -> mock(DeferringLoadBalancerExchangeFilterFunction.class));
    }

    @Test
    void withoutWebClient_registersOnlyInternalHttpClients() {
        withLoadBalancerBeans(new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(HttpServiceAutoConfiguration.class))
            .withBean(RestClientBuilderConfigurer.class, RestClientBuilderConfigurer::new)
            .withClassLoader(new FilteredClassLoader(WebClient.class)))
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).hasSingleBean(InternalHttpClients.class);
                assertThat(context).doesNotHaveBean(InternalWebClients.class);
            });
    }

    @Test
    void withoutRestClientStarter_skipsRestClientBeans() {
        withLoadBalancerBeans(new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(HttpServiceAutoConfiguration.class))
            .withClassLoader(new FilteredClassLoader(RestClientBuilderConfigurer.class)))
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).doesNotHaveBean(RestClientHttpServiceGroupConfigurer.class);
                assertThat(context).doesNotHaveBean(InternalHttpClients.class);
            });
    }

    @Test
    void withoutLoadBalancer_registersFactoriesWithoutLbAndSupportsDirectUrl() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ping", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Connection", "close");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
            exchange.close();
        });
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(HttpServiceAutoConfiguration.class))
                .withBean(RestClientBuilderConfigurer.class, RestClientBuilderConfigurer::new)
                .withClassLoader(new FilteredClassLoader(
                    DeferringLoadBalancerInterceptor.class,
                    DeferringLoadBalancerExchangeFilterFunction.class,
                    LoadBalancerRestClientHttpServiceGroupConfigurer.class,
                    BlockingLoadBalancerInterceptor.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(InternalHttpClients.class);
                    assertThat(context).hasSingleBean(InternalWebClients.class);
                    assertThat(context).doesNotHaveBean(LoadBalancerRestClientHttpServiceGroupConfigurer.class);

                    RestClient.Builder restBuilder = context.getBean(InternalHttpClients.class).restClient();
                    assertThat(interceptors(restBuilder))
                        .noneMatch(i -> i.getClass().getName().contains("loadbalancer"));
                    assertThat(restBuilder.baseUrl(baseUrl).build()
                        .get().uri("/ping").retrieve().body(String.class)).isEqualTo("ok");

                    WebClient.Builder webBuilder = context.getBean(InternalWebClients.class).webClient();
                    assertThat(filters(webBuilder))
                        .noneMatch(f -> f.getClass().getName().contains("loadbalancer"));
                    assertThat(webBuilder.baseUrl(baseUrl).build()
                        .get().uri("/ping").retrieve().bodyToMono(String.class).block()).isEqualTo("ok");
                });
        } finally {
            server.stop(0);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<ClientHttpRequestInterceptor> interceptors(RestClient.Builder builder) {
        Object value = ReflectionTestUtils.getField(builder, "interceptors");
        assertThat(value).isInstanceOf(List.class);
        return (List<ClientHttpRequestInterceptor>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<ExchangeFilterFunction> filters(WebClient.Builder builder) {
        Object value = ReflectionTestUtils.getField(builder, "filters");
        assertThat(value).isInstanceOf(List.class);
        return (List<ExchangeFilterFunction>) value;
    }
}
