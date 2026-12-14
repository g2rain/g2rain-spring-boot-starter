package com.g2rain.http;

import com.g2rain.common.model.Result;
import com.g2rain.common.web.PrincipalContext;
import com.g2rain.common.web.PrincipalContextHolder;
import com.g2rain.common.web.PrincipalHeaders;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import org.springframework.web.service.registry.HttpServiceGroup;
import org.springframework.web.service.registry.HttpServiceGroupConfigurer;

import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 分组配置器挂载的主体透传：请求带上 {@link PrincipalContextHolder} 中的主体请求头。
 *
 * @author alpha
 * @since 2026/12/14
 */
@SpringBootTest(classes = GroupConfigurerTest.TestApp.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GroupConfigurerTest {

    @LocalServerPort
    private int port;

    @Autowired
    @Qualifier("restClientHttpServiceGroupConfigurer")
    private RestClientHttpServiceGroupConfigurer groupConfigurer;

    @Autowired
    private HeaderCaptureController controller;

    @Test
    void groupClientPropagatesPrincipalHeaders() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:" + port);
        groupConfigurer.configureGroups(new SingleGroup(builder));
        DemoPrincipalClient client = HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(builder.build()))
            .exchangeAdapterDecorator(ResultFailureDecorator::new)
            .build()
            .createClient(DemoPrincipalClient.class);

        PrincipalContext context = PrincipalContext.of();
        context.setOrganId(10001L);
        context.setUserId(20002L);

        Result<String> result;
        try {
            result = PrincipalContextHolder.callWith(context, client::ping);
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }

        assertThat(result.getData()).isEqualTo("ok");
        assertThat(controller.lastOrganId).isEqualTo("10001");
        assertThat(controller.lastUserId).isEqualTo("20002");
    }

    private static final class SingleGroup implements HttpServiceGroupConfigurer.Groups<RestClient.Builder> {
        private final RestClient.Builder builder;

        private SingleGroup(RestClient.Builder builder) {
            this.builder = builder;
        }

        @Override
        public HttpServiceGroupConfigurer.Groups<RestClient.Builder> filterByName(String... groupNames) {
            return this;
        }

        @Override
        public HttpServiceGroupConfigurer.Groups<RestClient.Builder> filter(Predicate<HttpServiceGroup> predicate) {
            return this;
        }

        @Override
        public void forEachClient(HttpServiceGroupConfigurer.ClientCallback<RestClient.Builder> callback) {
            callback.withClient(null, builder);
        }

        @Override
        public void forEachClient(HttpServiceGroupConfigurer.InitializingClientCallback<RestClient.Builder> callback) {
        }

        @Override
        public void forEachProxyFactory(HttpServiceGroupConfigurer.ProxyFactoryCallback callback) {
        }

        @Override
        public void forEachGroup(HttpServiceGroupConfigurer.GroupCallback<RestClient.Builder> callback) {
        }
    }

    @SpringBootApplication
    @Import(HeaderCaptureController.class)
    static class TestApp {
    }

    @HttpExchange("/principal")
    interface DemoPrincipalClient {
        @GetExchange("/ping")
        Result<String> ping();
    }

    @RestController
    @RequestMapping("/principal")
    static class HeaderCaptureController {
        String lastOrganId;
        String lastUserId;

        @GetMapping("/ping")
        Result<String> ping(@RequestHeader HttpHeaders headers) {
            lastOrganId = headers.getFirst(PrincipalHeaders.ORGAN_ID.getUpper());
            lastUserId = headers.getFirst(PrincipalHeaders.USER_ID.getUpper());
            return Result.success("ok");
        }
    }
}
