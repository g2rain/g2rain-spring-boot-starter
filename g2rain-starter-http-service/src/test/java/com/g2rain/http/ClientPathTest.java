package com.g2rain.http;

import com.g2rain.common.model.Result;
import com.g2rain.http.contract.DemoClient;
import com.g2rain.http.contract.DemoDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * 验证 ①：客户端子接口上的类型级 {@code @HttpExchange} 对继承方法生效。
 *
 * @author alpha
 * @since 2026/12/14
 */
class ClientPathTest {

    @Test
    void clientTypeLevelHttpExchangePrefixesInheritedMethods() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        DemoClient client = proxy(builder, DemoClient.class);

        server.expect(requestTo("http://localhost/demo/list?name=a"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(successJson("list:a"), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost/demo/7"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(successJson("get:7"), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost/demo/save"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(content().json("{\"name\":\"n\"}"))
            .andRespond(withSuccess(successJson(1), MediaType.APPLICATION_JSON));

        assertThat(client.list("a").getData()).isEqualTo("list:a");
        assertThat(client.get(7L).getData()).isEqualTo("get:7");
        DemoDto dto = new DemoDto();
        dto.setName("n");
        assertThat(client.save(dto).getData()).isEqualTo(1L);
        server.verify();
    }

    /**
     * 类型级前缀写在父接口、子接口不标时，记录实际请求路径。
     */
    @Test
    void httpExchangeOnParentApiRecordsActualPaths() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        List<String> observed = new ArrayList<>();
        ParentPrefixedClient client = proxy(builder, ParentPrefixedClient.class);

        server.expect(request -> observed.add(describe(request.getMethod(), request.getURI())))
            .andRespond(withSuccess(successJson("list:a"), MediaType.APPLICATION_JSON));
        server.expect(request -> observed.add(describe(request.getMethod(), request.getURI())))
            .andRespond(withSuccess(successJson("get:7"), MediaType.APPLICATION_JSON));
        server.expect(request -> observed.add(describe(request.getMethod(), request.getURI())))
            .andRespond(withSuccess(successJson(1), MediaType.APPLICATION_JSON));

        client.list("a");
        client.get(7L);
        DemoDto dto = new DemoDto();
        dto.setName("n");
        client.save(dto);
        server.verify();

        // 实际观察：前缀在父接口上时，三次请求路径如下（用于结论，按实测锁定）
        assertThat(observed).containsExactly(
            "GET /demo/list?name=a",
            "GET /demo/7",
            "POST /demo/save"
        );
    }

    private static <T> T proxy(RestClient.Builder builder, Class<T> type) {
        return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(builder.build()))
            .build()
            .createClient(type);
    }

    private static String describe(HttpMethod method, URI uri) {
        String query = uri.getRawQuery();
        return method.name() + " " + uri.getRawPath() + (query != null ? "?" + query : "");
    }

    private static String successJson(Object data) {
        if (data instanceof String text) {
            return "{\"status\":200,\"data\":\"" + text + "\"}";
        }
        return "{\"status\":200,\"data\":" + data + "}";
    }

    @HttpExchange("/demo")
    interface ParentPrefixedApi {

        @GetExchange("/list")
        Result<String> list(@RequestParam("name") String name);

        @GetExchange("/{id}")
        Result<String> get(@PathVariable("id") Long id);

        @PostExchange("/save")
        Result<Long> save(@RequestBody DemoDto dto);
    }

    interface ParentPrefixedClient extends ParentPrefixedApi {
    }
}
