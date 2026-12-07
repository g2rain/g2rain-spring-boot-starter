package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.ExceptionProcessor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;

/**
 * 把业务异常渲染为某种协议的错误响应。
 *
 * <p>服务按需注册为 Bean；{@link ErrorRenderers} 按顺序取第一个支持当前请求的渲染器。
 * 未注册任何渲染器时由 {@link ResultErrorRenderer} 输出 HTTP 200 + {@code Result}。</p>
 *
 * @author alpha
 * @since 2026/12/7
 */
public interface ErrorRenderer extends Ordered {

    /**
     * 是否处理该请求的错误。
     *
     * @param request 当前请求
     * @return 处理时为 {@code true}
     */
    boolean supports(HttpServletRequest request);

    /**
     * 渲染错误响应；本地化由实现方调用 {@link ExceptionProcessor} 完成。
     *
     * @param ex      业务异常
     * @param request 当前请求
     * @return 状态码与响应体
     */
    RenderedError render(BusinessException ex, HttpServletRequest request);
}
