package com.g2rain.web.filters;


import com.g2rain.common.exception.BaseError;
import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.ExceptionConverter;
import com.g2rain.common.json.FailIgnoreFieldMixIn;
import com.g2rain.common.json.JsonCodec;
import com.g2rain.common.json.JsonCodecBuilder;
import com.g2rain.common.json.JsonCodecFactory;
import com.g2rain.common.model.Result;
import com.g2rain.web.autoconfigure.G2rainWebProperties;
import com.g2rain.web.exception.ErrorRenderers;
import com.g2rain.web.exception.RenderedError;
import jakarta.annotation.Nonnull;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * 全局异常过滤器（GlobalExceptionFilter）。
 *
 * <p>该 Filter 用于捕获整个 Servlet Filter 链中未被捕获的异常，
 * 转为 {@link BusinessException} 后经 {@link ErrorRenderers} 输出状态码与响应体。
 * </p>
 *
 * <p>特性：</p>
 * <ul>
 *     <li>捕获 {@link BusinessException}，经 {@link ErrorRenderers} 输出。</li>
 *     <li>捕获任意其他异常，将其转换为默认业务异常后再经 {@link ErrorRenderers} 输出。</li>
 *     <li>响应尚未提交且不是 SSE 时，按渲染结果写出 JSON。</li>
 *     <li>支持配置开关 {@code G2rainWebProperties.globalExceptionFilterUseCustomJson} 选择 JSON 序列化器：
 *         <ul>
 *             <li>false：使用轻量默认 {@link JsonCodecFactory#instance()}。</li>
 *             <li>true：使用自定义 {@link JsonCodecBuilder} 并支持 MixIn 配置。</li>
 *         </ul>
 *     </li>
 * </ul>
 *
 * <p>注意事项：</p>
 * <ul>
 *     <li>应与 {@link HttpWrapperFilter} 配合使用，以保证响应缓存和延迟写出行为。</li>
 *     <li>若 JSON 编码异常，将直接抛出 {@link IOException}。</li>
 *     <li>Filter 链执行顺序需优先于业务逻辑执行，以捕获全链路异常。</li>
 * </ul>
 *
 * @author alpha
 * @since 2025/10/5
 */
@Slf4j
public class GlobalExceptionFilter extends OncePerRequestFilter {

    /**
     * 错误渲染器，决定状态码与响应体。
     */
    private final ErrorRenderers renderers;

    /**
     * JSON 编解码工具，用于将 {@link Result} 对象序列化为 JSON 字符串。
     * <p>
     * 可通过 {@code G2rainWebProperties.globalExceptionFilterUseCustomJson} 配置选择：
     * <ul>
     *     <li>默认实例 {@link JsonCodecFactory#instance()}。</li>
     *     <li>自定义实例 {@link JsonCodecBuilder} 并支持 MixIn 配置 {@link FailIgnoreFieldMixIn}。</li>
     * </ul>
     * </p>
     */
    private final JsonCodec jsonCodec;

    /**
     * 构造函数。
     *
     * @param renderers  错误渲染器
     * @param properties Web 模块配置属性，用于控制是否使用自定义 JSON 编解码器
     */
    public GlobalExceptionFilter(ErrorRenderers renderers, G2rainWebProperties properties) {
        this.renderers = renderers;
        // 根据开关选择序列化器
        if (properties.isGlobalExceptionFilterUseCustomJson()) {
            this.jsonCodec = JsonCodecBuilder.builder().withDefaults().withConfig(jsonMapper -> {
                jsonMapper.addMixIn(Result.class, FailIgnoreFieldMixIn.class);
                jsonMapper.addMixIn(BaseError.class, FailIgnoreFieldMixIn.class);
            }).build();
        } else {
            this.jsonCodec = JsonCodecFactory.instance();
        }
    }

    /**
     * 核心过滤方法。
     * <p>
     * 1. 执行下游 Filter 链。
     * 2. 捕获 {@link BusinessException} 与其他异常，并转为业务异常。
     * 3. 经 {@link ErrorRenderers} 得到状态码与响应体。
     * 4. 响应未提交且不是 SSE 时，将 JSON 写回客户端。
     * </p>
     *
     * @param request  Servlet 请求对象
     * @param response Servlet 响应对象
     * @param chain    Filter 链对象
     * @throws IOException 如果响应输出发生 IO 错误
     */
    @Override
    public void doFilterInternal(@Nonnull HttpServletRequest request, @Nonnull HttpServletResponse response, @Nonnull FilterChain chain) throws IOException {
        RenderedError rendered = null;
        try {
            // 执行下游 Filter 链
            chain.doFilter(request, response);
        } catch (BusinessException e) {
            log.error("业务异常处理-{}: {}", e.getClass().getSimpleName(), e.getMessage(), e);
            rendered = renderers.render(e, request);
        } catch (Exception e) {
            log.error("系统异常处理-{}: {}", e.getClass().getSimpleName(), e.getMessage(), e);
            // 捕获其他异常，转换为默认业务异常
            BusinessException be = ExceptionConverter.findBusinessExceptionOrDefault(e);
            rendered = renderers.render(be, request);
        } finally {
            // 响应未提交且非 SSE 时写回异常信息 JSON
            String contentType = response.getContentType();
            boolean eventStream = Objects.nonNull(contentType)
                && contentType.toLowerCase().startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
            if (Objects.nonNull(rendered) && !response.isCommitted() && !eventStream) {
                // 1. 设置状态码和 Header
                response.setStatus(rendered.status());
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                // 2. 使用二进制流写入，防止 getWriter() 冲突
                byte[] jsonBytes = jsonCodec.obj2byte(rendered.body());
                // 明确告知浏览器大小
                response.setContentLength(jsonBytes.length);
                response.getOutputStream().write(jsonBytes);
                response.getOutputStream().flush();
            }
        }
    }
}
