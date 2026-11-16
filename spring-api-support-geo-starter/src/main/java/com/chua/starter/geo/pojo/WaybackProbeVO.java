package com.chua.starter.geo.pojo;

/**
 * Wayback 最大缩放级别探测响应
 *
 * <p>替代原先 {@code Map.of("maxZoom", 18)} 的返回结构，字段名与前端
 * {@code { maxZoom: number }} 一致。</p>
 *
 * @param maxZoom 最大可用缩放级别，Web 版固定为 18
 *
 * @since 1.0.0
 * @author CH
 */
public record WaybackProbeVO(
        int maxZoom
) {
}
