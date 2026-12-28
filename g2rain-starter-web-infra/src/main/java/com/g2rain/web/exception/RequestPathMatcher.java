package com.g2rain.web.exception;

import com.g2rain.common.utils.Strings;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Objects;

/**
 * 按 Ant 风格路径判断请求是否命中。先去掉 context-path，路径为空时按 {@code /}。
 *
 * <p>供各服务的渲染器实现 {@link ErrorRenderer#supports}。</p>
 *
 * @param patterns 路径模式
 * @author alpha
 * @since 2026/12/7
 */
public record RequestPathMatcher(List<String> patterns) {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /**
     * 当前请求去掉 context-path 后是否命中任一模式。
     *
     * @param request 当前请求
     * @return 命中时为 {@code true}
     */
    public boolean matches(HttpServletRequest request) {
        if (Objects.isNull(patterns) || patterns.isEmpty()) {
            return false;
        }

        String path = requestPath(request);
        for (String pattern : patterns) {
            if (Strings.isNotBlank(pattern) && MATCHER.match(pattern, path)) {
                return true;
            }
        }

        return false;
    }

    private static String requestPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (Objects.nonNull(path) && Strings.isNotBlank(contextPath) && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        if (Strings.isBlank(path)) {
            return "/";
        }

        return stripTrailingSlash(path);
    }

    /**
     * 去掉末尾斜杠，根路径 {@code /} 保持不变。
     *
     * @param path 请求路径
     * @return 去掉末尾斜杠后的路径
     */
    private static String stripTrailingSlash(String path) {
        if (path.length() <= 1 || !path.endsWith("/")) {
            return path;
        }

        return path.substring(0, path.length() - 1);
    }
}
