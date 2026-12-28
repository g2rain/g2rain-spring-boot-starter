package com.g2rain.department.principal;

import com.g2rain.department.principal.support.DepartmentPrincipalRestClient;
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
class DepartmentPrincipalRestClientConfigTest {

    @Test
    void httpServiceClientUsesConfiguredUrlAndPaths() throws IOException {
        AtomicReference<String> seenPath = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            seenPath.set(exchange.getRequestURI().getPath());
            byte[] body = "{\"status\":200,\"data\":\"/dept/a\"}".getBytes(StandardCharsets.UTF_8);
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
                    DepartmentPrincipalAutoConfiguration.class))
                .withClassLoader(new FilteredClassLoader(FeignClient.class))
                .withPropertyValues(
                    "g2rain.principal.department.service-url=" + serviceUrl,
                    "g2rain.principal.department.service-path=custom_dept_relation",
                    "g2rain.principal.department.path-business=/custom_enrichment")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(DepartmentPrincipalRestClient.class);
                    DepartmentPrincipalClient client = context.getBean(DepartmentPrincipalClient.class);
                    assertThat(client.getPrincipalEnrichment(1L, 2L).getData()).isEqualTo("/dept/a");
                    assertThat(seenPath.get()).isEqualTo("/custom_dept_relation/custom_enrichment");
                });
        } finally {
            server.stop(0);
        }
    }
}
