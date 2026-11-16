package com.chua.starter.geo.pojo;

/**
 * Wayback 最大缩放级别探测请求
 *
 * <p>替代原先 {@code @RequestBody Map<String, Object>}，字段与前端
 * {@code { versionId: string; lat: number; lng: number }} 一致。
 * Web 版当前不读取这些参数，但保留类型以固定接口契约。</p>
 *
 * @param versionId Wayback 版本标识，前端必传
 * @param lat       纬度（WGS84），前端必传
 * @param lng       经度（WGS84），前端必传
 *
 * @since 1.0.0
 * @author CH
 */
public record WaybackProbeRequest(
        String versionId,
        double lat,
        double lng
) {
}
