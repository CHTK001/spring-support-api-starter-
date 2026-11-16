package com.chua.starter.geo.pojo;

import java.util.List;

/**
 * 图源详情条目
 *
 * <p>替代 {@code Map.of("id", ..., "name", ..., "url", ..., "subdomains", ...,
 * "maxZoom", ..., "attribution", ...)} 的内层结构。外层仍以图源 id 为键
 * （键集合随配置变化），因此外层保留 {@code Map}，内层改为本 record；
 * 字段名与前端 {@code TileSource}（apps/vue-support-geo-starter/src/types/index.ts）一致。</p>
 *
 * @param id         图源标识
 * @param name       图源显示名
 * @param url        瓦片 URL 模板，可能为 null
 * @param subdomains 子域列表，可能为 null 或空列表
 * @param maxZoom    最大缩放级别
 * @param attribution 版权归属说明，可能为 null
 *
 * @since 1.0.0
 * @author CH
 */
public record GeoTileSourceVO(
        String id,
        String name,
        String url,
        List<String> subdomains,
        int maxZoom,
        String attribution
) {
}
