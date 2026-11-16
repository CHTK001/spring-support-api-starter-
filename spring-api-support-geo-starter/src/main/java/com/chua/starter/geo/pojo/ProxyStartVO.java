package com.chua.starter.geo.pojo;

/**
 * 瓦片代理启动结果
 *
 * <p>替代原先 {@code Map.of("proxyUrl", "", "status", "not_supported")}。
 * Web 版为占位实现，恒返回空地址与 not_supported。</p>
 *
 * @param proxyUrl 代理地址，Web 版恒为空字符串
 * @param status   启动状态，Web 版恒为 not_supported
 *
 * @since 1.0.0
 * @author CH
 */
public record ProxyStartVO(
        String proxyUrl,
        String status
) {
}
