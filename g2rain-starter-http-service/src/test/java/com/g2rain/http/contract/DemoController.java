package com.g2rain.http.contract;

import com.g2rain.common.model.Result;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务端：实现契约，前缀写在 {@code @RequestMapping}。
 *
 * @author alpha
 * @since 2026/12/14
 */
@RestController
@RequestMapping("/demo")
public class DemoController implements DemoApi {

    @Override
    public Result<String> list(String name) {
        return Result.success("list:" + name);
    }

    @Override
    public Result<String> get(Long id) {
        return Result.success("get:" + id);
    }

    @Override
    public Result<Long> save(DemoDto dto) {
        return Result.success(1L);
    }
}
