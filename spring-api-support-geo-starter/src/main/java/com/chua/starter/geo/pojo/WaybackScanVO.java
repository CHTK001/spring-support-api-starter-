package com.chua.starter.geo.pojo;

/**
 * Wayback 元数据扫描响应
 *
 * <p>替代原先 {@code Map.of("scanId", ..., "status", ..., "releases", ...)} 的返回结构，
 * 字段名与前端使用方式一致。</p>
 *
 * @param scanId   扫描任务标识，格式为 scan_ 前缀加毫秒时间戳
 * @param status   扫描状态，Web 版固定为 completed
 * @param releases 扫描到的发布版本数量，Web 版固定为 0
 *
 * @since 1.0.0
 * @author CH
 */
public record WaybackScanVO(
        String scanId,
        String status,
        int releases
) {
}
