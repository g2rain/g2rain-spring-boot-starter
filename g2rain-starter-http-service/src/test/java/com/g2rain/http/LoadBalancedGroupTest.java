package com.g2rain.http;

import com.g2rain.common.model.Result;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.loadbalancer.LoadBalancerRestClientHttpServiceGroupConfigurer;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.registry.ImportHttpServices;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 分组未配 base-url 与配 {@code lb://} 时，均按服务名负载均衡到多个实例。
 *
 * @author alpha
 * @since 2026/12/14
 */
class LoadBalancedGroupTest {

    private static HttpServer serverA;
    private static HttpServer serverB;
    private static final AtomicInteger HITS_A = new AtomicInteger();
    private static final AtomicInteger HITS_B = new AtomicInteger();

    private static synchronized void registerInstances(DynamicPropertyRegistry registry) throws IOException {
        if (serverA == null) {
            serverA = startServer("A", HITS_A);
            serverB = startServer("B", HITS_B);
        }
        String uriA = "http://127.0.0.1:" + serverA.getAddress().getPort();
        String uriB = "http://127.0.0.1:" + serverB.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.demo-service[0].uri", () -> uriA);
        registry.add("spring.cloud.discovery.client.simple.instances.demo-service[1].uri", () -> uriB);
    }

    @AfterAll
    static void stopServers() {
        if (serverA != null) {
            serverA.stop(0);
            serverA = null;
        }
        if (serverB != null) {
            serverB.stop(0);
            serverB = null;
        }
    }

    private static HttpServer startServer(String id, AtomicInteger hits) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ping", exchange -> handle(exchange, id, hits));
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        return server;
    }

    private static void handle(com.sun.net.httpserver.HttpExchange exchange, String id, AtomicInteger hits)
        throws IOException {
        exchange.getRequestBody().readAllBytes();
        hits.incrementAndGet();
        byte[] body = ("{\"status\":200,\"data\":\"" + id + "\"}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.getResponseHeaders().add("Connection", "close");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
        exchange.close();
    }

    @HttpExchange
    interface DemoServiceClient {
        @GetExchange("/ping")
        Result<String> ping();
    }

    @Nested
    @SpringBootTest(classes = WithoutBaseUrlApp.class)
    @DirtiesContext
    class WithoutBaseUrl {

        @DynamicPropertySource
        static void props(DynamicPropertyRegistry registry) throws IOException {
            registerInstances(registry);
        }

        @Autowired
        private ApplicationContext context;

        @Autowired
        private DemoServiceClient client;

        @BeforeEach
        void clearHits() {
            HITS_A.set(0);
            HITS_B.set(0);
        }

        @Test
        void loadBalancesWithoutBaseUrl() {
            assertThat(context.getBeansOfType(LoadBalancerRestClientHttpServiceGroupConfigurer.class)).hasSize(1);
            for (int i = 0; i < 4; i++) {
                assertThat(client.ping().getData()).isIn("A", "B");
            }
            assertThat(HITS_A.get()).isGreaterThan(0);
            assertThat(HITS_B.get()).isGreaterThan(0);
        }
    }

    @Nested
    @SpringBootTest(
        classes = WithLbBaseUrlApp.class,
        properties = "spring.http.client.service.group.demo-service.base-url=lb://demo-service"
    )
    @DirtiesContext
    class WithLbBaseUrl {

        @DynamicPropertySource
        static void props(DynamicPropertyRegistry registry) throws IOException {
            registerInstances(registry);
        }

        @Autowired
        private ApplicationContext context;

        @Autowired
        private DemoServiceClient client;

        @BeforeEach
        void clearHits() {
            HITS_A.set(0);
            HITS_B.set(0);
        }

        @Test
        void loadBalancesWithLbBaseUrl() {
            assertThat(context.getBeansOfType(LoadBalancerRestClientHttpServiceGroupConfigurer.class)).hasSize(1);
            for (int i = 0; i < 4; i++) {
                assertThat(client.ping().getData()).isIn("A", "B");
            }
            assertThat(HITS_A.get()).isGreaterThan(0);
            assertThat(HITS_B.get()).isGreaterThan(0);
        }
    }

    @SpringBootApplication
    @ImportHttpServices(group = "demo-service", types = DemoServiceClient.class)
    static class WithoutBaseUrlApp {
    }

    @SpringBootApplication
    @ImportHttpServices(group = "demo-service", types = DemoServiceClient.class)
    static class WithLbBaseUrlApp {
    }
}
