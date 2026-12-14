package com.g2rain.http.contract;

import org.springframework.web.service.annotation.HttpExchange;

/**
 * 客户端：类型级路径前缀写在子接口上。
 *
 * @author alpha
 * @since 2026/12/14
 */
@HttpExchange("/demo")
public interface DemoClient extends DemoApi {
}
