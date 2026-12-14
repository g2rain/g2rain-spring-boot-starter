package com.g2rain.http;

import com.g2rain.common.model.PageSelectListDto;
import com.g2rain.common.model.Result;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 客户端展开的查询串经 Controller 绑定回 DTO，字段与原对象一致。
 *
 * @author alpha
 * @since 2026/12/14
 */
@SpringBootTest(classes = QueryObjectBindingTest.TestApp.class)
@AutoConfigureMockMvc
class QueryObjectBindingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void expandedQueryBindsBackToDtoIncludingNestedPage() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AtomicReference<URI> captured = new AtomicReference<>();
        server.expect(request -> captured.set(request.getURI()))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("{\"status\":200,\"data\":null}", MediaType.APPLICATION_JSON));

        BindingClient client = HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(builder.build()))
            .customArgumentResolver(new QueryObjectArgumentResolver(3))
            .build()
            .createClient(BindingClient.class);

        QueryDto query = new QueryDto();
        query.setName("alpha");
        query.setAge(18);
        PageSelectListDto<QueryDto> page = new PageSelectListDto<>();
        page.setPageNum(2);
        page.setPageSize(15);
        page.setQuery(query);
        client.selectPage(page);
        server.verify();

        URI uri = captured.get();
        assertThat(uri).isNotNull();
        var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        assertThat(params.getFirst("pageNum")).isEqualTo("2");
        assertThat(params.getFirst("pageSize")).isEqualTo("15");
        assertThat(params.getFirst("query.name")).isEqualTo("alpha");
        assertThat(params.getFirst("query.age")).isEqualTo("18");

        // Controller 用与 PageSelectListDto 同结构的具体类型接收，验证展开串可按 MVC 规则绑回
        mockMvc.perform(get("/bind/page")
                .param("pageNum", params.getFirst("pageNum"))
                .param("pageSize", params.getFirst("pageSize"))
                .param("query.name", params.getFirst("query.name"))
                .param("query.age", params.getFirst("query.age")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.pageNum").value(2))
            .andExpect(jsonPath("$.data.pageSize").value(15))
            .andExpect(jsonPath("$.data.query.name").value("alpha"))
            .andExpect(jsonPath("$.data.query.age").value(18));
    }

    @SpringBootApplication
    @Import(EchoController.class)
    static class TestApp {
    }

    @RestController
    @RequestMapping("/bind")
    static class EchoController {

        @GetMapping("/page")
        Result<PageQuery> page(PageQuery page) {
            return Result.success(page);
        }
    }

    @HttpExchange("/bind")
    interface BindingClient {
        @GetExchange("/page")
        Result<PageSelectListDto<QueryDto>> selectPage(PageSelectListDto<QueryDto> page);
    }

    /**
     * 与 {@link PageSelectListDto} 相同的可绑定结构（具体类型，避免泛型擦除影响 DataBinder）。
     */
    @Getter
    @Setter
    static class PageQuery {
        private QueryDto query;
        private int pageNum;
        private int pageSize;
    }

    @Getter
    @Setter
    static class QueryDto {
        private String name;
        private Integer age;
    }
}
