package com.smarterp.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handle(Exception e) {
        if (e instanceof AccessDeniedException) return error(403, "权限不足");
        if (e instanceof ArithmeticException) return error(400, "计算结果超出数量范围");
        if (e instanceof ResponseStatusException status)
            return error(status.getStatusCode().value(), status.getReason());
        if (e instanceof DuplicateKeyException) return error(409, "记录已存在");
        if (e instanceof org.springframework.dao.DataIntegrityViolationException)
            return error(409, "请检查数据范围或关联记录");
        if (e instanceof HttpMessageNotReadableException || e instanceof MethodArgumentTypeMismatchException)
            return error(400, "请求格式或参数类型错误");
        if (e instanceof ErrorResponse web && web.getStatusCode().is4xxClientError()) {
            int code = web.getStatusCode().value();
            return error(code, switch (code) {
                case 404 -> "接口不存在";
                case 405 -> "请求方法不支持";
                default -> "请检查请求参数";
            });
        }
        log.error("请求处理异常", e);
        return error(500, "服务内部错误");
    }

    private ResponseEntity<Result<Void>> error(int code, String message) {
        return ResponseEntity.status(code).body(Result.error(code, message));
    }
}
