package com.chua.starter.geo.model;

import java.util.List;

/**
 * 全局应用设置，对应 geo属性 的运行时快照。
 *
 * @param tiandituToken         天地图 令牌
 * @param proxyEnabled          代理是否启用
 * @param proxyUrl              代理地址
 * @param defaultConcurrency    默认并发数
 * @param defaultZoom           默认缩放级别
 * @param defaultFormat         默认输出格式
 * @param defaultSource         默认图源
 * @param customSources         自定义图源列表
 * @param cesiumIonToken        铯 Ion 令牌
 * @param debugMode             调试模式
 * @param memoryBudgetMb        内存预算（MB）
 * @param allowInvalidCerts     是否允许无效 HTTPS 证书
 * @param tileCacheEnabled      瓦片缓存是否启用
 * @param tileCacheMaxSizeMb    瓦片缓存上限（MB）
 * @param minExportSuccessRatio 最小导出成功率阈值
 * @param exportBufferMb        导出缓冲区大小（MB）
 * @param emptyTileProbeAction  空瓦片探测行为
 * @author CH
 * @since 1.0.0
 */
public record AppSettings(
        String tiandituToken,
        Boolean proxyEnabled,
        String proxyUrl,
        int defaultConcurrency,
        int defaultZoom,
        String defaultFormat,
        String defaultSource,
        List<CustomTileSource> customSources,
        String cesiumIonToken,
        Boolean debugMode,
        int memoryBudgetMb,
        Boolean allowInvalidCerts,
        Boolean tileCacheEnabled,
        int tileCacheMaxSizeMb,
        Double minExportSuccessRatio,
        int exportBufferMb,
        String emptyTileProbeAction) {

    /**
     * 创建仅包含运行时有效项的设置快照（其余字段保持空值/零值）。
     *
     * @param tiandituToken      天地图 令牌
     * @param proxyEnabled       代理是否启用
     * @param proxyUrl           代理地址
     * @param defaultConcurrency 默认并发数
     * @param defaultZoom        默认缩放级别
     * @param defaultFormat      默认输出格式
     * @param allowInvalidCerts  是否允许无效 HTTPS 证书
     * @param tileCacheEnabled   瓦片缓存是否启用
     * @param tileCacheMaxSizeMb 瓦片缓存上限（MB）
     * @return 设置快照
     */
    public static AppSettings of(String tiandituToken, Boolean proxyEnabled, String proxyUrl,
                                 int defaultConcurrency, int defaultZoom, String defaultFormat,
                                 Boolean allowInvalidCerts, Boolean tileCacheEnabled, int tileCacheMaxSizeMb) {
        return new AppSettings(tiandituToken, proxyEnabled, proxyUrl, defaultConcurrency, defaultZoom,
                defaultFormat, null, null, null, null, 0, allowInvalidCerts, tileCacheEnabled,
                tileCacheMaxSizeMb, null, 0, null);
    }
}
