package com.g2rain.http;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.model.Result;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.service.annotation.GetExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link InternalHttpClients}：每次返回不同 Builder；本模块不注册 {@link RestClient.Builder} Bean。
 *
 * @author alpha
 * @since 2026/12/14
 */
@SpringBootTest(classes = InternalHttpClientsTest.TestApp.class,
    properties = {
        "spring.cloud.discovery.client.simple.instances.demo[0].uri=http://localhost:8080",
        "g2rain.http.test.path=/resolved-path"
    })
class InternalHttpClientsTest {

    private static HttpServer server;
    private static final AtomicReference<String> LAST_PATH = new AtomicReference<>();

    @DynamicPropertySource
    static void serverUrl(DynamicPropertyRegistry registry) throws IOException {
        if (server == null) {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                exchange.getRequestBody().readAllBytes();
                String path = exchange.getRequestURI().getPath();
                LAST_PATH.set(path);
                byte[] body;
                if ("/fail".equals(path)) {
                    body = "{\"status\":500,\"errorCode\":\"E001\",\"errorKind\":\"FAILED_PRECONDITION\",\"errorMessage\":\"boom\"}"
                        .getBytes(StandardCharsets.UTF_8);
                } else {
                    body = "{\"status\":200,\"data\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
                }
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.getResponseHeaders().add("Connection", "close");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
                exchange.close();
            });
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
        }
        String instanceUri = "http://127.0.0.1:" + server.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.http-clients-test[0].uri", () -> instanceUri);
        registry.add("g2rain.http.test.base-url", () -> "http://http-clients-test");
    }

    @Autowired(required = false)
    private InternalHttpClients internalHttpClients;

    @Autowired
    private ConfigurableListableBeanFactory beanFactory;

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    @Test
    void restClientReturnsDistinctBuildersWithLoadBalancer() {
        assertThat(internalHttpClients).as("InternalHttpClients should be registered when LoadBalancer is present")
            .isNotNull();
        RestClient.Builder first = internalHttpClients.restClient();
        RestClient.Builder second = internalHttpClients.restClient();
        assertThat(first).isNotSameAs(second);
        assertThat(interceptors(first)).anyMatch(DeferringLoadBalancerInterceptor.class::isInstance);
        assertThat(interceptors(second)).anyMatch(DeferringLoadBalancerInterceptor.class::isInstance);
    }

    @Test
    void doesNotRegisterRestClientBuilderBeanFromThisModule() {
        assertThat(beanFactory.containsBean("internalHttpClients")).isTrue();
        assertThat(beanFactory.isTypeMatch("internalHttpClients", RestClient.Builder.class)).isFalse();
    }

    @Test
    void clientResolvesPlaceholdersAndThrowsOnFailedResult() {
        assertThat(internalHttpClients).isNotNull();
        String baseUrl = beanFactory.resolveEmbeddedValue("${g2rain.http.test.base-url}");
        PlaceholderClient client = internalHttpClients.client(PlaceholderClient.class, baseUrl);

        assertThat(client.ok().getData()).isEqualTo("ok");
        assertThat(LAST_PATH.get()).isEqualTo("/resolved-path");

        assertThatThrownBy(client::fail).isInstanceOf(BusinessException.class);
        assertThat(LAST_PATH.get()).isEqualTo("/fail");
    }

    @Test
    void baseUrlPrefersServiceUrlAndNormalizesServicePathSlash() {
        assertThat(InternalHttpClients.baseUrl("http://localhost:8080", "ignored", "api"))
            .isEqualTo("http://localhost:8080/api");
        assertThat(InternalHttpClients.baseUrl("", "g2rain-infra", "g2rain_raindrop"))
            .isEqualTo("http://g2rain-infra/g2rain_raindrop");
        assertThat(InternalHttpClients.baseUrl(null, "g2rain-infra", "g2rain_raindrop"))
            .isEqualTo("http://g2rain-infra/g2rain_raindrop");

        String withoutSlash = InternalHttpClients.baseUrl("http://localhost:8080", "svc", "organ");
        String withSlash = InternalHttpClients.baseUrl("http://localhost:8080", "svc", "/organ");
        assertThat(withoutSlash).isEqualTo("http://localhost:8080/organ");
        assertThat(withSlash).isEqualTo(withoutSlash);
    }

    @SuppressWarnings("unchecked")
    private static List<ClientHttpRequestInterceptor> interceptors(RestClient.Builder builder) {
        Object value = ReflectionTestUtils.getField(builder, "interceptors");
        assertThat(value).isInstanceOf(List.class);
        return (List<ClientHttpRequestInterceptor>) value;
    }

    interface PlaceholderClient {
        @GetExchange("${g2rain.http.test.path:/default-path}")
        Result<String> ok();

        @GetExchange("/fail")
        Result<String> fail();
    }

    @SpringBootApplication
    static class TestApp {
    }
}
