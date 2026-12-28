package com.g2rain.data.isolation;

import com.g2rain.data.isolation.support.OrganHierarchyRestClient;
import com.g2rain.http.HttpServiceAutoConfiguration;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * HTTP Service 实现与 Feign 共用 {@code service-url}/{@code service-path}/{@code path-*} 配置。
 *
 * @author alpha
 * @since 2026/12/14
 */
class IsolationRestClientConfigTest {

    @Test
    void organHierarchyClientUsesConfiguredUrlAndPaths() throws IOException {
        AtomicReference<String> seenPath = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            seenPath.set(exchange.getRequestURI().getPath());
            byte[] body = "{\"status\":200,\"data\":true}".getBytes(StandardCharsets.UTF_8);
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
        String serviceUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                    RestClientAutoConfiguration.class,
                    HttpServiceAutoConfiguration.class,
                    IsolationAutoConfiguration.class))
                .withClassLoader(new FilteredClassLoader(FeignClient.class))
                .withPropertyValues(
                    "g2rain.data.isolation.service-url=" + serviceUrl,
                    "g2rain.data.isolation.service-path=custom_organ",
                    "g2rain.data.isolation.path-business=/custom_hierarchy")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(OrganHierarchyRestClient.class);
                    OrganHierarchyClient client = context.getBean(OrganHierarchyClient.class);
                    assertThat(client.checkHierarchyRelation(2L, 1L).getData()).isTrue();
                    assertThat(seenPath.get()).isEqualTo("/custom_organ/custom_hierarchy");
                });
        } finally {
            server.stop(0);
        }
    }
}
