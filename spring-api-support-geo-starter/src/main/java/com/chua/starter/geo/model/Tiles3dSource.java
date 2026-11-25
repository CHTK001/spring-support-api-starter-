package com.chua.starter.geo.model;

import java.util.Map;

/**
 * 3D 瓷砖 数据源配置，支持 铯 Ion 资产和自定义 URL。
 *
 * @param type            数据源类型：铯_ion 或 url
 * @param assetId         铯 Ion 资产 标识（类型=铯_ion 时必填）
 * @param accessToken     铯 Ion Access 令牌（类型=铯_ion 时必填）
 * @param tilesetQueryUrl 直接 URL 模式的 tileset.json 地址（类型=url 时必填）
 * @param headers         额外请求头（如 授权）
 * @author CH
 * @since 1.0.0
 */
public record Tiles3dSource(
        String type,
        Long assetId,
        String accessToken,
        String tilesetQueryUrl,
        Map<String, String> headers) {
}
