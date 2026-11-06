package com.simcare.backend.platform.web;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.data.redis.RedisConnectionFailureException;
@RestControllerAdvice
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<?> api(ApiException error) {
        return ResponseEntity.status(error.status).body(new ApiResponse<>(error.code, error.getMessage(), null));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class, org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ResponseEntity<?> invalid(Exception error) {
        return api(new ApiException(400, "INVALID_INPUT", "请检查必填字段、格式及长度"));
    }
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<?> duplicate() {
        return api(new ApiException(409, "USERNAME_EXISTS", "用户名已存在，请更换用户名"));
    }
    @ExceptionHandler({DataAccessException.class, RedisConnectionFailureException.class})
    public ResponseEntity<?> unavailable(Exception error) {
        LOG.error("Storage unavailable, type={}", error.getClass().getSimpleName());
        return api(new ApiException(503, "SERVICE_UNAVAILABLE", "服务暂时不可用，请稍后重试"));
    }
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<?> missing() { return api(new ApiException(404, "NOT_FOUND", "接口不存在")); }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<?> method() { return api(new ApiException(405, "METHOD_NOT_ALLOWED", "请求方法不支持")); }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> unexpected(Exception error) {
        LOG.error("Request failed, type={}", error.getClass().getSimpleName());
        return api(new ApiException(500, "INTERNAL_ERROR", "服务异常，请稍后重试"));
    }
}
