package com.comp.config;

import com.comp.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateKeyException.class)
    public Result<?> handleDuplicateKey(DuplicateKeyException exception) {
        return Result.fail(409, "数据已存在或存在重复操作，请刷新后重试");
    }

    @ExceptionHandler(SecurityException.class)
    public Result<?> handleSecurity(SecurityException exception) {
        return Result.fail(403, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Result<?> handleBadRequest(IllegalArgumentException exception) {
        return Result.fail(400, exception.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<?> handleUnexpected(Exception exception) {
        log.error("未处理的服务器异常", exception);
        return Result.fail(500, "系统处理失败，请稍后重试或联系管理员");
    }
}
