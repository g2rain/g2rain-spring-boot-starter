package com.g2rain.web.client;

import com.g2rain.common.utils.Strings;
import com.g2rain.common.web.PrincipalContext;
import com.g2rain.common.web.PrincipalContextHolder;
import com.g2rain.common.web.PrincipalHeaders;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * 出站主体头拦截器：把当前线程 {@link PrincipalContext} 的主体头（机构、用户、追踪号、语言等）写入 {@code RestClient} 请求，
 * 头的取值与 Feign 透传一致，均来自 {@link PrincipalContext#getHeaders()}。
 *
 * <p>只挂在调用 g2rain 体系内服务的客户端上；调用外部服务（模型厂商、第三方开放平台等）的客户端不要挂，
 * 避免把身份信息带出系统。本类不注册为 Bean，也不挂到全局 {@code RestClient.Builder}。</p>
 *
 * <p>写入前先删除 {@link PrincipalHeaders} 定义的全部头，再写入当前上下文的主体头，请求上已有的主体头（包括当前上下文里
 * 没有值的那些）都不会被转发，防止伪造；无主体时同样删除，只是不再写入。</p>
 *
 * <pre>{@code
 * RestClient.builder()
 *     .requestInterceptor(new PrincipalHeaderInterceptor())
 *     .build();
 * }</pre>
 *
 * @author alpha
 * @since 2026/12/3
 */
public final class PrincipalHeaderInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        PrincipalContext context = PrincipalContextHolder.get();
        replace(request.getHeaders(), Objects.isNull(context) ? Map.of() : context.getHeaders());
        return execution.execute(request, body);
    }

    /**
     * 先删除 {@link PrincipalHeaders} 定义的全部头（大小写两种写法），再写入给定主体头。
     * <p>
     * 用于请求头可能混入不可信输入的场景，例如按工具入参组装的请求：
     * </p>
     * <pre>{@code
     * spec.headers(headers -> PrincipalHeaderInterceptor.replace(headers, principal.getHeaders()));
     * }</pre>
     *
     * @param target  出站请求头
     * @param headers 要写入的主体头，通常为 {@link PrincipalContext#getHeaders()}；为空时只删除
     */
    public static void replace(HttpHeaders target, Map<?, ?> headers) {
        for (PrincipalHeaders header : PrincipalHeaders.values()) {
            target.remove(header.getUpper());
            target.remove(header.getLower());
        }

        write(headers, target::set);
    }

    /**
     * 把主体头逐个交给写入方，只写不删；跳过非字符串的键、非集合的值和空白值。
     * <p>
     * 供不含外来请求头的新建请求复用，例如 MCP 客户端的 {@code java.net.http.HttpRequest.Builder}：
     * </p>
     * <pre>{@code
     * PrincipalHeaderInterceptor.write(principal.getHeaders(), builder::setHeader);
     * }</pre>
     *
     * @param headers 主体头，通常为 {@link PrincipalContext#getHeaders()}
     * @param writer  写入方，参数依次为头名、头值
     */
    public static void write(Map<?, ?> headers, BiConsumer<String, String> writer) {
        for (Map.Entry<?, ?> entry : headers.entrySet()) {
            if (!(entry.getKey() instanceof String n) || !(entry.getValue() instanceof Collection<?> v)) {
                continue;
            }

            for (Object value : v) {
                if (value instanceof String text && Strings.isNotBlank(text)) {
                    writer.accept(n, text);
                }
            }
        }
    }
}
