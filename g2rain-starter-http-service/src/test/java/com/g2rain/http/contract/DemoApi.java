package com.g2rain.http.contract;

import com.g2rain.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * HTTP Service 契约验证用的接口。
 *
 * @author alpha
 * @since 2026/12/14
 */
public interface DemoApi {

    @GetExchange("/list")
    @Operation(summary = "按名称查询列表")
    Result<String> list(@Parameter(description = "名称") @RequestParam("name") String name);

    @GetExchange("/{id}")
    @Operation(summary = "按标识查询")
    Result<String> get(@Parameter(description = "标识") @PathVariable("id") Long id);

    @PostExchange("/save")
    @Operation(summary = "保存")
    Result<Long> save(@Parameter(description = "请求体") @RequestBody DemoDto dto);
}
