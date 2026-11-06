package com.simcare.backend.platform.web;
import org.slf4j.MDC;
public class ApiResponse<T> {
    public final String code;
    public final String message;
    public final T data;
    public final String traceId;
    public ApiResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = MDC.get("traceId");
    }
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("OK", "操作成功", data);
    }
}
