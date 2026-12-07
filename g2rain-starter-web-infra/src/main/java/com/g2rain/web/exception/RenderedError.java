package com.g2rain.web.exception;

/**
 * 渲染结果：HTTP 状态码与响应体（由 JSON 编解码器序列化）。
 *
 * @param status HTTP 状态码
 * @param body   响应体
 * @author alpha
 * @since 2026/12/7
 */
public record RenderedError(int status, Object body) {

}
