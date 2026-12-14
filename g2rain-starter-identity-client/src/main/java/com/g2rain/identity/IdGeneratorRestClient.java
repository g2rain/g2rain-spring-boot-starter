package com.g2rain.identity;


import com.g2rain.common.model.Result;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

/**
 * HTTP Service 实现的 ID 生成服务客户端。
 *
 * @author alpha
 * @since 2026/12/14
 */
public interface IdGeneratorRestClient extends IdGeneratorClient {

    @Override
    @GetExchange("${g2rain.id.generator.path-snowflake:/snowflake}")
    Result<Long> getSnowflakeId();

    @Override
    @GetExchange("${g2rain.id.generator.path-business:/business}")
    Result<Long> getBusinessId(@RequestParam(value = "bizTag", required = false) String bizTag);
}
