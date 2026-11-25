package com.chua.starter.geo.model;

/**
 * 多边形顶点坐标（WGS-84 经纬度）。
 *
 * @param lat 纬度
 * @param lng 经度
 * @author CH
 * @since 1.0.0
 */
public record PolygonPoint(double lat, double lng) {
}
