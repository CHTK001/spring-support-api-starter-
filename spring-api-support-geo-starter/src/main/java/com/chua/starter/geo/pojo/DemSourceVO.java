package com.chua.starter.geo.pojo;

/**
 * DEM 数据源条目
 *
 * <p>替代 {@code Map.of("id", ..., "name", ..., "maxZoom", ...)} 的内层结构。
 * 外层仍以数据源 id 为键（键集合随枚举变化），因此外层保留 {@code Map}，
 * 内层改为本 record，JSON 形状不变（前端 {@code DemSource} 可继续解析）。</p>
 *
 * @param id      数据源标识，如 terrarium
 * @param name    数据源显示名，如 AWS Terrain (Terrarium)
 * @param maxZoom 数据源支持的最大缩放级别
 *
 * @since 1.0.0
 * @author CH
 */
public record DemSourceVO(
        String id,
        String name,
        int maxZoom
) {
}
