package com.g2rain.http;

import com.g2rain.common.utils.Strings;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 协议调用用的 RestClient 构建器工厂：每次返回新的 Builder，已挂主体透传与 DEBUG 日志。
 *
 * <p>负载均衡是可选能力：调用时经 {@link ObjectProvider} 按需取拦截器；没有时只支持 {@code http(s)://}
 * 直连地址，{@code lb://} 地址会在调用时由客户端报错。不依赖自动配置的先后顺序。</p>
 * <p>不注册 {@link RestClient.Builder} 类型的 Bean，以免顶替 Boot 默认构建器。</p>
 *
 * @author alpha
 * @since 2026/12/14
 */
public final class InternalHttpClients {

    private static final String HTTP_SCHEME = "http";

    private final RestClientBuilderConfigurer restClientBuilderConfigurer;
    private final ObjectProvider<?> loadBalancerInterceptorProvider;
    private final ConfigurableBeanFactory beanFactory;
    private final QueryObjectArgumentResolver queryObjectArgumentResolver;

    InternalHttpClients(RestClientBuilderConfigurer restClientBuilderConfigurer,
                        ObjectProvider<?> loadBalancerInterceptorProvider,
                        ConfigurableBeanFactory beanFactory,
                        QueryObjectArgumentResolver queryObjectArgumentResolver) {
        this.restClientBuilderConfigurer = restClientBuilderConfigurer;
        this.loadBalancerInterceptorProvider = loadBalancerInterceptorProvider;
        this.beanFactory = beanFactory;
        this.queryObjectArgumentResolver = queryObjectArgumentResolver;
    }

    /**
     * 拼出站根地址：{@code serviceUrl} 非空用它，否则 {@code http://} + {@code serviceName}，再接 {@code servicePath}。
     *
     * <pre>{@code
     * InternalHttpClients.baseUrl("http://localhost:8080", "g2rain-infra", "g2rain_raindrop");
     * // → http://localhost:8080/g2rain_raindrop
     * InternalHttpClients.baseUrl("", "g2rain-infra", "/g2rain_raindrop");
     * // → http://g2rain-infra/g2rain_raindrop
     * }</pre>
     *
     * @param serviceUrl  直连地址，非空时优先
     * @param serviceName 服务名（无直连地址时作为主机名）
     * @param servicePath 接口基础路径
     * @return 出站根地址
     */
    public static String baseUrl(String serviceUrl, String serviceName, String servicePath) {
        String root = Strings.isNotBlank(serviceUrl)
            ? serviceUrl
            : UriComponentsBuilder.newInstance().scheme(HTTP_SCHEME).host(serviceName).build().toUriString();
        return UriComponentsBuilder.fromUriString(root).path(servicePath).build().toUriString();
    }

    /**
     * 每次返回新的 RestClient 构建器：Boot 配置 +（若有）延迟负载均衡拦截器 + 主体透传 + 请求日志。
     *
     * @return 新的 {@link RestClient.Builder}
     */
    public RestClient.Builder restClient() {
        RestClient.Builder builder = restClientBuilderConfigurer.configure(RestClient.builder());
        Object interceptor = loadBalancerInterceptorProvider.getIfAvailable();
        if (interceptor instanceof ClientHttpRequestInterceptor clientHttpRequestInterceptor) {
            builder.requestInterceptor(clientHttpRequestInterceptor);
        }
        return builder
            .requestInterceptor(new PrincipalHeaderInterceptor())
            .requestInterceptor(new RequestLogInterceptor());
    }

    /**
     * 按 {@code baseUrl} 创建 HTTP Service 代理：与分组配置相同的失败 {@code Result} 装饰、查询对象展开，
     * 并解析接口上的 {@code ${…}} 占位符。
     *
     * @param type    HTTP Service 接口
     * @param baseUrl 出站根地址（含服务路径前缀）
     * @param <T>     接口类型
     * @return 代理实例
     */
    public <T> T client(Class<T> type, String baseUrl) {
        RestClient restClient = restClient().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(restClient))
            .exchangeAdapterDecorator(ResultFailureDecorator::new)
            .customArgumentResolver(queryObjectArgumentResolver)
            .embeddedValueResolver(beanFactory::resolveEmbeddedValue)
            .build()
            .createClient(type);
    }
}
