package com.g2rain.web.exception;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.SystemErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 数据库约束异常处理：按 Spring 统一后的异常类型返回可读的错误码，与具体数据库无关。
 *
 * <p>Spring 已把各数据库的错误码翻译为统一类型：唯一键冲突为 {@link DuplicateKeyException}，
 * 非空、长度、外键等其余约束为 {@link DataIntegrityViolationException}。数据库原始报错只写日志，不返回调用方。</p>
 *
 * <p>优先于 {@link GlobalExceptionHandler}，否则会被其 {@code Exception} 兜底先接住。</p>
 *
 * @author alpha
 * @since 2026/11/21
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(prefix = "g2rain.web", name = {"enabled", "global-exception-handler-enabled"}, havingValue = "true", matchIfMissing = true)
public class DataAccessExceptionHandler {

    /**
     * 错误渲染器，决定状态码与响应体。
     */
    private final ErrorRenderers errorRenderers;

    /**
     * 构造函数
     *
     * @param errorRenderers 错误渲染器
     */
    public DataAccessExceptionHandler(ErrorRenderers errorRenderers) {
        this.errorRenderers = errorRenderers;
    }

    /**
     * 唯一键冲突：数据已存在。
     *
     * @param rsp 响应
     * @param ex  唯一键冲突异常
     * @return {@link SystemErrorCode#DATA_EXISTS} 响应，由渲染器决定，缺省为 200
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Object> handleDuplicateKey(HttpServletRequest request, HttpServletResponse rsp, DuplicateKeyException ex) {
        log.error("唯一键冲突异常处理-{}: {}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
        return respond(request, rsp, SystemErrorCode.DATA_EXISTS);
    }

    /**
     * 其余约束违反：非空、长度、外键等。
     *
     * @param rsp 响应
     * @param ex  约束违反异常
     * @return {@link SystemErrorCode#DATA_CONSTRAINT_VIOLATED} 响应，由渲染器决定，缺省为 200
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleIntegrityViolation(HttpServletRequest request, HttpServletResponse rsp,
                                                           DataIntegrityViolationException ex) {
        log.error("数据约束异常处理-{}: {}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
        return respond(request, rsp, SystemErrorCode.DATA_CONSTRAINT_VIOLATED);
    }

    /**
     * 按错误码组装响应。
     *
     * @param request   请求
     * @param rsp       响应
     * @param errorCode 错误码
     * @return 统一响应
     */
    private ResponseEntity<Object> respond(HttpServletRequest request, HttpServletResponse rsp, SystemErrorCode errorCode) {
        return GlobalExceptionHandler.respond(request, rsp, errorRenderers, new BusinessException(errorCode));
    }
}
