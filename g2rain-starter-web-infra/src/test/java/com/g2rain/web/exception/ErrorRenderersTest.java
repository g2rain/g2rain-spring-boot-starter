package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.DefaultExceptionProcessor;
import com.g2rain.common.exception.SystemErrorCode;
import com.g2rain.common.model.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

@DisplayName("错误渲染器选择测试")
class ErrorRenderersTest {

    @Test
    @DisplayName("两个渲染器按顺序选择")
    void selectsByOrder() {
        StubRenderer first = new StubRenderer(0, true, 418);
        StubRenderer second = new StubRenderer(10, true, 422);
        ErrorRenderers renderers = new ErrorRenderers(List.of(second, first), fallback());
        BusinessException ex = new BusinessException(SystemErrorCode.PARAM_INVALID);

        RenderedError rendered = renderers.render(ex, null);

        assertSame(first.rendered, rendered);
        assertEquals(418, rendered.status());
    }

    @Test
    @DisplayName("前面的渲染器不支持时选择后面的")
    void skipsUnsupported() {
        StubRenderer first = new StubRenderer(0, false, 418);
        StubRenderer second = new StubRenderer(10, true, 422);
        ErrorRenderers renderers = new ErrorRenderers(List.of(second, first), fallback());

        RenderedError rendered = renderers.render(new BusinessException(SystemErrorCode.PARAM_INVALID), null);

        assertSame(second.rendered, rendered);
        assertEquals(422, rendered.status());
    }

    @Test
    @DisplayName("都不支持时落到 ResultErrorRenderer")
    void fallsBackToResultRenderer() {
        StubRenderer first = new StubRenderer(0, false, 418);
        StubRenderer second = new StubRenderer(10, false, 422);
        ResultErrorRenderer result = fallback();
        ErrorRenderers renderers = new ErrorRenderers(List.of(second, first), result);

        RenderedError rendered = renderers.render(new BusinessException(SystemErrorCode.PARAM_INVALID), null);

        assertEquals(200, rendered.status());
        Result<?> body = assertInstanceOf(Result.class, rendered.body());
        assertEquals(SystemErrorCode.PARAM_INVALID.kind(), body.getErrorKind());
    }

    private static ResultErrorRenderer fallback() {
        return new ResultErrorRenderer(new DefaultExceptionProcessor(null));
    }

    private static final class StubRenderer implements ErrorRenderer {

        private final int order;
        private final boolean support;
        private final RenderedError rendered;

        private StubRenderer(int order, boolean support, int status) {
            this.order = order;
            this.support = support;
            this.rendered = new RenderedError(status, "stub-" + status);
        }

        @Override
        public boolean supports(HttpServletRequest request) {
            return support;
        }

        @Override
        public RenderedError render(BusinessException ex, HttpServletRequest request) {
            return rendered;
        }

        @Override
        public int getOrder() {
            return order;
        }
    }
}
