package cn.guangji.common;
public record ApiResponse<T>(String code, String message, T data, String traceId) {}
