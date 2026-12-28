package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.OrderComparator;

import java.util.ArrayList;
import java.util.List;

/**
 * 按顺序持有错误渲染器，取第一个支持当前请求的渲染器输出。
 *
 * <p>都不支持时使用构造时传入的 {@link ResultErrorRenderer}。</p>
 *
 * @author alpha
 * @since 2026/12/7
 */
public final class ErrorRenderers {

    private final List<ErrorRenderer> renderers;

    private final ResultErrorRenderer fallback;

    /**
     * @param renderers 协议渲染器；按 {@link org.springframework.core.Ordered} 排序后使用
     * @param fallback  都不支持时使用的缺省渲染器
     */
    public ErrorRenderers(List<ErrorRenderer> renderers, ResultErrorRenderer fallback) {
        List<ErrorRenderer> ordered = new ArrayList<>(renderers);
        OrderComparator.sort(ordered);
        this.renderers = List.copyOf(ordered);
        this.fallback = fallback;
    }

    /**
     * 取第一个支持当前请求的渲染器输出；都不支持时用缺省渲染器。
     *
     * @param ex      业务异常
     * @param request 当前请求
     * @return 状态码与响应体
     */
    public RenderedError render(BusinessException ex, HttpServletRequest request) {
        for (ErrorRenderer renderer : renderers) {
            if (renderer.supports(request)) {
                return renderer.render(ex, request);
            }
        }

        return fallback.render(ex, request);
    }
}
