package com.g2rain.http;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证 ②③：Controller 实现 {@code @HttpExchange} 契约时的路径与 OpenAPI。
 *
 * @author alpha
 * @since 2026/12/14
 */
@SpringBootTest(classes = ControllerContractTest.TestApp.class, webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ControllerContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void controllerPathsMatchRequestMappingPrefixOnce() throws Exception {
        mockMvc.perform(get("/demo/list").param("name", "a"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value("list:a"));
        mockMvc.perform(get("/demo/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value("get:7"));
        mockMvc.perform(post("/demo/save")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"n\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value(1));
        mockMvc.perform(get("/demo/demo/list").param("name", "a"))
            .andExpect(status().isNotFound());
    }

    @Test
    void openApiDocumentsHttpExchangeController() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/demo/list']").exists())
            .andExpect(jsonPath("$.paths['/demo/{id}']").exists())
            .andExpect(jsonPath("$.paths['/demo/save']").exists())
            .andExpect(jsonPath("$.paths['/demo/demo/list']").doesNotExist())
            .andExpect(jsonPath("$.paths['/demo/list'].get.summary").value("按名称查询列表"))
            .andExpect(jsonPath("$.paths['/demo/list'].get.parameters[*].name", hasItem("name")))
            .andExpect(jsonPath("$.paths['/demo/list'].get.parameters[?(@.name=='name')].description",
                hasItem("名称")))
            .andExpect(jsonPath("$.paths.keys()", not(hasItem("/demo/demo/list"))));
    }

    @SpringBootApplication(scanBasePackages = "com.g2rain.http.contract")
    static class TestApp {
    }
}
