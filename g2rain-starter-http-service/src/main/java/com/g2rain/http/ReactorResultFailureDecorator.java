package com.g2rain.http;

import com.g2rain.common.exception.ExceptionConverter;
import com.g2rain.common.json.JsonCodecFactory;
import com.g2rain.common.model.Result;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.service.invoker.HttpExchangeAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.ReactorHttpExchangeAdapterDecorator;
import reactor.core.publisher.Mono;

/**
 * 响应式契约调用结果装饰器：在 {@link Mono} 上 DEBUG 输出响应体；{@link Result} 失败时抛业务异常；不拆 {@code data}。
 *
 * @author alpha
 * @since 2026/12/14
 */
@Slf4j
public final class ReactorResultFailureDecorator extends ReactorHttpExchangeAdapterDecorator {

    public ReactorResultFailureDecorator(HttpExchangeAdapter delegate) {
        super(delegate);
    }

    @Override
    public <T> Mono<T> exchangeForBodyMono(HttpRequestValues requestValues, ParameterizedTypeReference<T> bodyType) {
        return super.exchangeForBodyMono(requestValues, bodyType).doOnNext(ReactorResultFailureDecorator::check);
    }

    @Override
    public <T> Mono<ResponseEntity<T>> exchangeForEntityMono(HttpRequestValues values, ParameterizedTypeReference<T> bodyType) {
        return super.exchangeForEntityMono(values, bodyType).doOnNext(entity -> check(entity.getBody()));
    }

    private static void check(@Nullable Object body) {
        if (log.isDebugEnabled()) {
            log.debug("[HttpService][Response] body={}", JsonCodecFactory.instance().obj2str(body));
        }
        if (body instanceof Result<?> result && !result.isSuccess()) {
            throw ExceptionConverter.of(result);
        }
    }
}
