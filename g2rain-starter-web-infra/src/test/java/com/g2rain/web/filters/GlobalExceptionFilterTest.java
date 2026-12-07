package com.g2rain.web.filters;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.DefaultExceptionProcessor;
import com.g2rain.common.exception.SystemErrorCode;
import com.g2rain.web.autoconfigure.G2rainWebProperties;
import com.g2rain.web.exception.ErrorRenderer;
import com.g2rain.web.exception.ErrorRenderers;
import com.g2rain.web.exception.RenderedError;
import com.g2rain.web.exception.ResultErrorRenderer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("全局异常过滤器测试")
class GlobalExceptionFilterTest {

    @Test
    @DisplayName("测试渲染器返回 418 时按该状态输出")
    void writesRendererStatus() throws ServletException, IOException {
        GlobalExceptionFilter filter = filter(new FixedStatusRenderer(418));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, failingChain());

        assertEquals(418, response.getStatus());
        assertTrue(response.getContentAsString().contains("teapot"));
    }

    @Test
    @DisplayName("未注册协议渲染器时输出 200 与带 errorKind 的 Result")
    void writesResultWhenOnlyDefaultRenderer() throws ServletException, IOException {
        ResultErrorRenderer renderer = new ResultErrorRenderer(new DefaultExceptionProcessor(null));
        GlobalExceptionFilter filter = new GlobalExceptionFilter(
            new ErrorRenderers(List.of(), renderer), new G2rainWebProperties());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, failingChain());

        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"errorKind\":\"INVALID_ARGUMENT\""));
    }

    @Test
    @DisplayName("SSE 响应不写")
    void skipsEventStream() throws ServletException, IOException {
        GlobalExceptionFilter filter = filter(new FixedStatusRenderer(418));
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(204);
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);

        filter.doFilter(new MockHttpServletRequest(), response, failingChain());

        assertEquals(204, response.getStatus());
        assertEquals(0, response.getContentAsByteArray().length);
    }

    private static GlobalExceptionFilter filter(ErrorRenderer renderer) {
        return new GlobalExceptionFilter(
            new ErrorRenderers(List.of(renderer), new ResultErrorRenderer(new DefaultExceptionProcessor(null))),
            new G2rainWebProperties());
    }

    private static FilterChain failingChain() {
        return (request, response) -> {
            throw new BusinessException(SystemErrorCode.PARAM_INVALID);
        };
    }

    private static final class FixedStatusRenderer implements ErrorRenderer {

        private final int status;

        private FixedStatusRenderer(int status) {
            this.status = status;
        }

        @Override
        public boolean supports(HttpServletRequest request) {
            return true;
        }

        @Override
        public RenderedError render(BusinessException ex, HttpServletRequest request) {
            return new RenderedError(status, "teapot");
        }

        @Override
        public int getOrder() {
            return 0;
        }
    }
}
