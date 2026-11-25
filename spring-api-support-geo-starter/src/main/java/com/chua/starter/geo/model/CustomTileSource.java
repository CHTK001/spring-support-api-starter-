package com.chua.starter.geo.model;

/**
 * 自定义瓦片图源配置。
 *
 * @param id         图源唯一标识
 * @param name       图源显示名称
 * @param url        瓦片 URL 模板
 * @param subdomains 子域名列表（逗号分隔）
 * @param maxZoom    最大支持缩放级别
 * @param scheme     URL 协议方案（http/https）
 * @author CH
 * @since 1.0.0
 */
public record CustomTileSource(String id, String name, String url, String subdomains, int maxZoom, String scheme) {
}
