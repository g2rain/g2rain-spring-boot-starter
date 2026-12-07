package com.g2rain.web.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("请求路径匹配测试")
class RequestPathMatcherTest {

    @Test
    @DisplayName("去掉 context-path 后匹配")
    void matchesAfterContextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/app");
        request.setRequestURI("/app/v1/chat");

        RequestPathMatcher matcher = new RequestPathMatcher(List.of("/v1/**"));

        assertTrue(matcher.matches(request));
        assertFalse(new RequestPathMatcher(List.of("/app/**")).matches(request));
    }

    @Test
    @DisplayName("末尾斜杠与模式等价")
    void stripsTrailingSlash() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/mcp/");

        assertTrue(new RequestPathMatcher(List.of("/mcp")).matches(request));
    }

    @Test
    @DisplayName("去掉 context-path 后路径为空时按根路径")
    void blankPathMatchesRoot() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/app");
        request.setRequestURI("/app");

        assertTrue(new RequestPathMatcher(List.of("/")).matches(request));
        assertFalse(new RequestPathMatcher(List.of("/v1/**")).matches(request));
    }

    @Test
    @DisplayName("多个模式命中其中之一")
    void matchesAnyPattern() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/v1/chat");

        RequestPathMatcher matcher = new RequestPathMatcher(List.of("/other/**", "/v1/**"));

        assertTrue(matcher.matches(request));
        assertFalse(new RequestPathMatcher(List.of()).matches(request));
    }
}
