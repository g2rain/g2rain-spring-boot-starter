package com.g2rain.http;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeanUtils;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;

/**
 * GET 无注解且非简单类型的参数按 Bean 属性展开为查询参数；嵌套 Bean 用点号路径，显式栈迭代、深度可配。
 *
 * @author alpha
 * @since 2026/12/14
 */
public final class QueryObjectArgumentResolver implements HttpServiceArgumentResolver {

    private final int maxDepth;

    /**
     * @param maxDepth 嵌套 Bean 深度上限（根为 0），缺省由自动配置注入 3
     */
    public QueryObjectArgumentResolver(int maxDepth) {
        this.maxDepth = maxDepth;
    }

    @Override
    public boolean resolve(@Nullable Object argument, MethodParameter parameter, HttpRequestValues.Builder requestValues) {
        if (!HttpMethod.GET.equals(requestValues.getHttpMethod())) {
            return false;
        }
        if (parameter.hasParameterAnnotations()) {
            return false;
        }

        Class<?> type = parameter.getParameterType();
        if (BeanUtils.isSimpleValueType(type) || type.isArray() || Collection.class.isAssignableFrom(type) || Map.class.isAssignableFrom(type)) {
            return false;
        }

        if (Objects.nonNull(argument)) {
            expand(argument, requestValues);
        }
        return true;
    }

    private void expand(Object bean, HttpRequestValues.Builder requestValues) {
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame(bean, "", 0));

        while (!stack.isEmpty()) {
            Frame frame = stack.pop();
            PropertyDescriptor[] descriptors = BeanUtils.getPropertyDescriptors(frame.bean().getClass());
            for (PropertyDescriptor descriptor : descriptors) {
                if ("class".equals(descriptor.getName())) {
                    continue;
                }
                Method reader = descriptor.getReadMethod();
                if (Objects.isNull(reader)) {
                    continue;
                }

                Object value;
                try {
                    value = reader.invoke(frame.bean());
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(
                        "Failed to read property '" + path(frame.prefix(), descriptor.getName()) + "'", ex);
                }
                if (Objects.isNull(value)) {
                    continue;
                }

                String name = path(frame.prefix(), descriptor.getName());
                Class<?> valueType = value.getClass();
                if (BeanUtils.isSimpleValueType(valueType)) {
                    requestValues.addRequestParameter(name, Objects.toString(value));
                    continue;
                }
                if (value instanceof Collection<?> collection) {
                    for (Object element : collection) {
                        if (Objects.nonNull(element)) {
                            requestValues.addRequestParameter(name, Objects.toString(element));
                        }
                    }
                    continue;
                }
                if (valueType.isArray()) {
                    int length = Array.getLength(value);
                    for (int j = 0; j < length; j++) {
                        Object element = Array.get(value, j);
                        if (Objects.nonNull(element)) {
                            requestValues.addRequestParameter(name, Objects.toString(element));
                        }
                    }
                    continue;
                }
                if (value instanceof Map<?, ?>) {
                    continue;
                }

                int nextDepth = frame.depth() + 1;
                if (nextDepth > maxDepth) {
                    throw new IllegalStateException(
                        "Query object nesting exceeds max depth " + maxDepth + " at '" + name + "'");
                }
                stack.push(new Frame(value, name, nextDepth));
            }
        }
    }

    private static String path(String prefix, String property) {
        return prefix.isEmpty() ? property : prefix + "." + property;
    }

    private record Frame(Object bean, String prefix, int depth) {

    }
}
