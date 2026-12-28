package com.g2rain.http;

import com.g2rain.common.json.JsonCodecFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * 协议调用用的 WebClient 构建器工厂：每次返回新的 Builder，已挂 DEBUG 日志。
 *
 * <p>与 {@link InternalHttpClients} 拆开，是为了让 servlet 服务不加载任何 WebClient 类型。</p>
 * <p>负载均衡是可选能力：调用时经 {@link ObjectProvider} 按需取过滤器；没有时只支持 {@code http(s)://}
 * 直连地址，{@code lb://} 地址会在调用时由客户端报错。不依赖自动配置的先后顺序。</p>
 * <p>不注册 {@link WebClient.Builder} 类型的 Bean，以免顶替 Boot 默认构建器。</p>
 *
 * @author alpha
 * @since 2026/12/14
 */
@Slf4j
public final class InternalWebClients {

    private final ObjectProvider<WebClientCustomizer> webClientCustomizers;
    private final ObjectProvider<?> loadBalancerFilterProvider;

    InternalWebClients(ObjectProvider<WebClientCustomizer> webClientCustomizers,
                       ObjectProvider<?> loadBalancerFilterProvider) {
        this.webClientCustomizers = webClientCustomizers;
        this.loadBalancerFilterProvider = loadBalancerFilterProvider;
    }

    /**
     * 每次返回新的 WebClient 构建器：Boot {@link WebClientCustomizer} +（若有）延迟负载均衡过滤器 + 请求日志。
     * <p>不加主体透传：响应式链路取不到线程变量中的主体。</p>
     *
     * @return 新的 {@link WebClient.Builder}
     */
    public WebClient.Builder webClient() {
        WebClient.Builder builder = WebClient.builder();
        webClientCustomizers.orderedStream().forEach(customizer -> customizer.customize(builder));
        Object filter = loadBalancerFilterProvider.getIfAvailable();
        if (filter instanceof ExchangeFilterFunction exchangeFilterFunction) {
            builder.filter(exchangeFilterFunction);
        }
        return builder.filter(requestLogFilter());
    }

    static ExchangeFilterFunction requestLogFilter() {
        return (request, next) -> {
            if (log.isDebugEnabled()) {
                String headerStr = JsonCodecFactory.instance()
                    .obj2str(RequestLogInterceptor.headersForLogging(request.headers()));
                log.debug("[HttpService][Request] url={} headers={} body={}",
                    request.url(), headerStr, null);
            }
            return next.exchange(request);
        };
    }
}
