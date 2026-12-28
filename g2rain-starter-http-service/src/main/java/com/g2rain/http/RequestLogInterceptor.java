package com.g2rain.http;

import com.g2rain.common.json.JsonCodec;
import com.g2rain.common.json.JsonCodecFactory;
import com.g2rain.common.utils.Strings;
import com.g2rain.common.web.PrincipalHeaders;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RestClient 请求 DEBUG 日志：输出 URL、经解码的主体名称类请求头、请求体；格式与 feign-plus 对齐。
 *
 * @author alpha
 * @since 2026/12/14
 */
@Slf4j
public final class RequestLogInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        if (log.isDebugEnabled()) {
            String bodyStr = body.length > 0 ? new String(body, StandardCharsets.UTF_8) : null;
            JsonCodec jsonCodec = JsonCodecFactory.instance();
            String headerStr = jsonCodec.obj2str(headersForLogging(request.getHeaders()));
            log.debug("[HttpService][Request] url={} headers={} body={}",
                request.getURI(), headerStr, bodyStr
            );
        }
        return execution.execute(request, body);
    }

    /**
     * 构造仅用于日志输出的 Header 副本：{@link PrincipalHeaders#NAME}、{@link PrincipalHeaders#ORGAN_NAME} 先 URL 解码。
     * <p>使用 {@link HttpHeaders#forEach} / {@link HttpHeaders#headerSet}，不走已弃用的 {@code asMultiValueMap()}。</p>
     *
     * @param headers 原始请求头
     * @return 供日志序列化的副本；入参为空时返回空 Map
     */
    public static Map<String, Collection<String>> headersForLogging(HttpHeaders headers) {
        if (headers.isEmpty()) {
            return Map.of();
        }

        Map<String, Collection<String>> result = new LinkedHashMap<>(headers.size());
        headers.forEach((name, values) -> {
            List<String> decoded = new ArrayList<>(values.size());
            for (String value : values) {
                decoded.add(safeDecode(name, value));
            }
            result.put(name, decoded);
        });
        return result;
    }

    private static String safeDecode(String key, String value) {
        if (Strings.isBlank(value)) {
            return value;
        }

        String keyLower = key.toLowerCase();
        String nameLower = PrincipalHeaders.NAME.getLower();
        String organNameLower = PrincipalHeaders.ORGAN_NAME.getLower();
        if (!nameLower.equals(keyLower) && !organNameLower.equals(keyLower)) {
            return value;
        }

        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
