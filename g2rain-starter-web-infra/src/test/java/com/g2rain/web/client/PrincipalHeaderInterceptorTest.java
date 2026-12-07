package com.g2rain.web.client;

import com.g2rain.common.web.PrincipalContext;
import com.g2rain.common.web.PrincipalContextHolder;
import com.g2rain.common.web.PrincipalHeaders;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link PrincipalHeaderInterceptor}：先删除全部主体头再写入上下文主体头；无主体时只删除；{@link PrincipalHeaderInterceptor#write} 跳过空白值。
 *
 * @author alpha
 * @since 2026/12/3
 */
public class PrincipalHeaderInterceptorTest {

    private static final String BUSINESS_HEADER = "X-SAMPLE";

    private static final ClientHttpResponse RESPONSE = mock(ClientHttpResponse.class);

    private final PrincipalHeaderInterceptor interceptor = new PrincipalHeaderInterceptor();

    @Test
    void withPrincipalOverridesPresentHeaders() throws Exception {
        PrincipalContext context = PrincipalContext.of();
        context.setOrganId(10001L);
        context.setUserId(20002L);

        HttpHeaders headers = new HttpHeaders();
        headers.add(PrincipalHeaders.USER_ID.getUpper(), "99999");
        ClientHttpResponse actual = callWith(context, headers);

        assertEquals("10001", headers.getFirst(PrincipalHeaders.ORGAN_ID.getUpper()));
        assertEquals(List.of("20002"), headers.get(PrincipalHeaders.USER_ID.getUpper()));
        assertEquals(RESPONSE, actual);
    }

    @Test
    void withPrincipalRemovesAbsentHeaders() throws Exception {
        PrincipalContext context = PrincipalContext.of();
        context.setUserId(20002L);

        HttpHeaders headers = new HttpHeaders();
        headers.add(PrincipalHeaders.MEMBER_ID.getUpper(), "88888");
        headers.add(PrincipalHeaders.VISITOR_ID.getLower(), "77777");
        headers.add(BUSINESS_HEADER, "keep");
        callWith(context, headers);

        assertFalse(headers.containsHeader(PrincipalHeaders.MEMBER_ID.getUpper()));
        assertFalse(headers.containsHeader(PrincipalHeaders.VISITOR_ID.getUpper()));
        assertEquals("keep", headers.getFirst(BUSINESS_HEADER));
    }

    @Test
    void withoutPrincipalRemovesForgedHeaders() throws IOException {
        HttpHeaders headers = new HttpHeaders();
        headers.add(PrincipalHeaders.USER_ID.getUpper(), "99999");
        headers.add(BUSINESS_HEADER, "keep");
        HttpRequest request = request(headers);
        ClientHttpRequestExecution execution = execution(request);

        byte[] body = new byte[0];
        assertEquals(RESPONSE, interceptor.intercept(request, body, execution));

        assertNull(headers.getFirst(PrincipalHeaders.USER_ID.getUpper()));
        assertEquals("keep", headers.getFirst(BUSINESS_HEADER));
        verify(execution).execute(request, body);
    }

    @Test
    void writeSkipsBlankValues() {
        Map<String, List<String>> source = Map.of(
            PrincipalHeaders.ORGAN_ID.getUpper(), List.of("10001"),
            PrincipalHeaders.NAME.getUpper(), List.of(" ")
        );
        Map<String, String> written = new LinkedHashMap<>();

        PrincipalHeaderInterceptor.write(source, written::put);

        assertEquals(Map.of(PrincipalHeaders.ORGAN_ID.getUpper(), "10001"), written);
    }

    private ClientHttpResponse callWith(PrincipalContext context, HttpHeaders headers) throws Exception {
        HttpRequest request = request(headers);
        ClientHttpRequestExecution execution = execution(request);
        byte[] body = new byte[0];
        ClientHttpResponse actual = PrincipalContextHolder.callWith(context,
            () -> interceptor.intercept(request, body, execution));
        verify(execution).execute(request, body);
        return actual;
    }

    private static HttpRequest request(HttpHeaders headers) {
        HttpRequest request = mock(HttpRequest.class);
        when(request.getHeaders()).thenReturn(headers);
        return request;
    }

    private static ClientHttpRequestExecution execution(HttpRequest request) throws IOException {
        ClientHttpRequestExecution execution = mock(ClientHttpRequestExecution.class);
        when(execution.execute(eq(request), any(byte[].class))).thenReturn(RESPONSE);
        return execution;
    }
}
