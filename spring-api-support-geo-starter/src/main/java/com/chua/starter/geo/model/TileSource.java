package com.chua.starter.geo.model;

import java.util.List;

/**
 * 瓦片图源配置，描述一个可用的地图瓦片服务。
 *
 * @param id          图源唯一标识，如 "google_satellite"
 * @param name        图源显示名称
 * @param url         瓦片 URL 模板，支持 {x}/{y}/{z}/{s} 占位符
 * @param subdomains  子域名列表，用于负载均衡
 * @param maxZoom     最大支持缩放级别
 * @param attribution 版权署名信息
 * @author CH
 * @since 1.0.0
 */
public record TileSource(
        String id,
        String name,
        String url,
        List<String> subdomains,
        int maxZoom,
        String attribution) {
}
