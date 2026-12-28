package com.g2rain.http;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.ErrorKind;
import com.g2rain.common.exception.ExceptionConverter;
import com.g2rain.common.model.Result;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.service.invoker.HttpExchangeAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link ResultFailureDecorator}：成功原样返回；失败抛出与 {@link ExceptionConverter#of} 一致的异常。
 *
 * @author alpha
 * @since 2026/12/14
 */
class ResultFailureDecoratorTest {

    private final HttpExchangeAdapter delegate = mock(HttpExchangeAdapter.class);
    private final ResultFailureDecorator decorator = new ResultFailureDecorator(delegate);
    private final HttpRequestValues values = HttpRequestValues.builder().build();
    private final ParameterizedTypeReference<Result<String>> type = new ParameterizedTypeReference<>() {
    };

    @Test
    void successResultReturnedAsIs() {
        Result<String> ok = Result.success("data");
        when(delegate.exchangeForBody(eq(values), eq(type))).thenReturn(ok);

        Result<String> actual = decorator.exchangeForBody(values, type);

        assertThat(actual).isSameAs(ok);
        assertThat(actual.getData()).isEqualTo("data");
    }

    @Test
    void failedResultThrowsBusinessException() {
        Result<String> failed = Result.error(ErrorKind.FAILED_PRECONDITION, "E001", "boom");
        when(delegate.exchangeForBody(eq(values), eq(type))).thenReturn(failed);

        BusinessException expected = ExceptionConverter.of(failed);
        assertThatThrownBy(() -> decorator.exchangeForBody(values, type))
            .isInstanceOf(BusinessException.class)
            .satisfies(ex -> {
                BusinessException actual = (BusinessException) ex;
                assertThat(actual.getErrorCode()).isEqualTo(expected.getErrorCode());
                assertThat(actual.getMessage()).isEqualTo(expected.getMessage());
            });
    }

    @Test
    void failedEntityBodyThrows() {
        Result<String> failed = Result.error(ErrorKind.FAILED_PRECONDITION, "E002", "bad");
        when(delegate.exchangeForEntity(any(), eq(type))).thenReturn(ResponseEntity.ok(failed));

        assertThatThrownBy(() -> decorator.exchangeForEntity(values, type))
            .isInstanceOf(BusinessException.class);
    }
}
