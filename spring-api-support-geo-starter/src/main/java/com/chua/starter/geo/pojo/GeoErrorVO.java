package com.chua.starter.geo.pojo;

/**
 * Geo 服务异常响应体
 *
 * <p>替代 {@code GlobalExceptionHandler} 两个处理器原先返回的
 * {@code Map.of("code", ..., "message", ...)}，组件顺序与原 {@code Map.of}
 * 保持一致。</p>
 *
 * @param code    错误码，业务异常取 {@code GeoException#getCode()}，未知异常固定为 ERROR
 * @param message 错误提示信息
 *
 * @since 1.0.0
 * @author CH
 */
public record GeoErrorVO(
        String code,
        String message
) {
}
