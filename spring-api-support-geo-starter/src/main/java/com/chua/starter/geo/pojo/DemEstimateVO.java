package com.chua.starter.geo.pojo;

/**
 * DEM 瓦片估算结果
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的估算响应，字段名与原 Map 键
 * （tileCount/zoom/source）保持一致；前端 {@code DownloadEstimate} 需要的
 * {@code tileCount}、{@code zoom} 均可直接读取。</p>
 *
 * @param tileCount 按边界与缩放级别估算出的瓦片数量
 * @param zoom      请求的缩放级别，原样回显
 * @param source    请求的 DEM 数据源标识，原样回显（未做合法性校验）
 *
 * @since 1.0.0
 * @author CH
 */
public record DemEstimateVO(
        long tileCount,
        Integer zoom,
        String source
) {
}
