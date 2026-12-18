package com.g2rain.http;

import com.g2rain.common.exception.ExceptionConverter;
import com.g2rain.common.json.JsonCodecFactory;
import com.g2rain.common.model.Result;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.service.invoker.HttpExchangeAdapter;
import org.springframework.web.service.invoker.HttpExchangeAdapterDecorator;
import org.springframework.web.service.invoker.HttpRequestValues;

/**
 * 契约调用结果装饰器：DEBUG 输出响应体（二进制响应只记类型，不做 JSON 序列化）；{@link Result} 失败时抛 {@link ExceptionConverter#of}；不拆 {@code data}。
 *
 * @author alpha
 * @since 2026/12/14
 */
@Slf4j
public final class ResultFailureDecorator extends HttpExchangeAdapterDecorator {

    public ResultFailureDecorator(HttpExchangeAdapter delegate) {
        super(delegate);
    }

    @Override
    public <T> @Nullable T exchangeForBody(HttpRequestValues requestValues, ParameterizedTypeReference<T> bodyType) {
        T body = super.exchangeForBody(requestValues, bodyType);
        return check(body);
    }

    @Override
    public <T> ResponseEntity<T> exchangeForEntity(HttpRequestValues requestValues,
                                                   ParameterizedTypeReference<T> bodyType) {
        ResponseEntity<T> entity = super.exchangeForEntity(requestValues, bodyType);
        check(entity.getBody());
        return entity;
    }

    private static <T> @Nullable T check(@Nullable T body) {
        if (log.isDebugEnabled()) {
            // 文件流等二进制响应无法也不应 JSON 序列化，只记类型
            if (body instanceof Resource || body instanceof byte[]) {
                log.debug("[HttpService][Response] binary body type={}", body.getClass().getSimpleName());
            } else {
                log.debug("[HttpService][Response] body={}", JsonCodecFactory.instance().obj2str(body));
            }
        }
        if (body instanceof Result<?> result && !result.isSuccess()) {
            throw ExceptionConverter.of(result);
        }
        return body;
    }
}
