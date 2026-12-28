package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.DefaultExceptionProcessor;
import com.g2rain.common.exception.SystemErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("全局异常处理器测试")
class GlobalExceptionHandlerTest {

    private CapturingRenderer renderer;
    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        renderer = new CapturingRenderer();
        handler = new GlobalExceptionHandler(new ErrorRenderers(List.of(renderer),
            new ResultErrorRenderer(new DefaultExceptionProcessor(null))));
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    @DisplayName("参数校验失败经渲染器输出")
    void validationGoesThroughRenderer() throws Exception {
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("sample", String.class);
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "body");
        binding.addError(new org.springframework.validation.FieldError(
            "body", "name", "", false, new String[]{"NotBlank"}, null, "must not be blank"));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(
            new MethodParameter(method, 0), binding);

        ResponseEntity<Object> entity = handler.handleValidationException(request, response, ex);

        assertEquals(418, entity.getStatusCode().value());
        assertEquals(SystemErrorCode.PARAM_INVALID.code(), renderer.captured.getErrorCode());
        assertNotNull(renderer.captured.getFieldErrors());
        assertEquals(1, renderer.captured.getFieldErrors().size());
    }

    @Test
    @DisplayName("业务异常经渲染器输出")
    void businessExceptionGoesThroughRenderer() {
        BusinessException ex = new BusinessException(SystemErrorCode.PARAM_INVALID);

        ResponseEntity<Object> entity = handler.handleException(request, response, ex);

        assertEquals(418, entity.getStatusCode().value());
        assertEquals(ex, renderer.captured);
    }

    @Test
    @DisplayName("兜底异常经渲染器输出")
    void fallbackExceptionGoesThroughRenderer() {
        ResponseEntity<Object> entity = handler.handleException(request, response, new IllegalStateException("boom"));

        assertEquals(418, entity.getStatusCode().value());
        assertEquals(SystemErrorCode.SYSTEM_INTERNAL_ERROR.code(), renderer.captured.getErrorCode());
    }

    @SuppressWarnings("unused")
    private void sample(String name) {
    }

    private static final class CapturingRenderer implements ErrorRenderer {

        private BusinessException captured;

        @Override
        public boolean supports(HttpServletRequest request) {
            return true;
        }

        @Override
        public RenderedError render(BusinessException ex, HttpServletRequest request) {
            this.captured = ex;
            return new RenderedError(418, "rendered");
        }

        @Override
        public int getOrder() {
            return 0;
        }
    }
}
