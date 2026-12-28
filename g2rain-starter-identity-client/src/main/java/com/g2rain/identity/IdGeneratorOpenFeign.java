package com.g2rain.identity;


import com.g2rain.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * OpenFeign 实现的 ID 生成服务客户端。
 *
 * @author alpha
 * @since 2025/12/30
 */
@FeignClient(name = "${g2rain.id.generator.service-name:g2rain-infra}", contextId = "idGeneratorClient", url = "${g2rain.id.generator.service-url:}", path = "${g2rain.id.generator.service-path:g2rain_raindrop}")
public interface IdGeneratorOpenFeign extends IdGeneratorClient {

    @Override
    @GetMapping(value = "${g2rain.id.generator.path-snowflake:/snowflake}")
    Result<Long> getSnowflakeId();

    @Override
    @GetMapping(value = "${g2rain.id.generator.path-business:/business}")
    Result<Long> getBusinessId(@RequestParam(value = "bizTag", required = false) String bizTag);
}
