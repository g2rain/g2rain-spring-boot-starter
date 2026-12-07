package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.ExceptionProcessor;
import com.g2rain.common.web.PrincipalContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;

/**
 * 缺省错误渲染器：HTTP 200 + 本地化后的 {@code Result}。
 *
 * @author alpha
 * @since 2026/12/7
 */
public class ResultErrorRenderer implements ErrorRenderer {

    private final ExceptionProcessor exceptionProcessor;

    /**
     * @param exceptionProcessor 本地化并组装 {@code Result}
     */
    public ResultErrorRenderer(ExceptionProcessor exceptionProcessor) {
        this.exceptionProcessor = exceptionProcessor;
    }

    @Override
    public boolean supports(HttpServletRequest request) {
        return true;
    }

    @Override
    public RenderedError render(BusinessException ex, HttpServletRequest request) {
        return new RenderedError(HttpServletResponse.SC_OK,
            exceptionProcessor.process(ex, PrincipalContextHolder.getAcceptLanguage()));
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
