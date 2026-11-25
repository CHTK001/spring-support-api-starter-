package com.chua.starter.geo.model;

/**
 * 地理边界框（Web Mercator 坐标系）。
 * 表示一个矩形区域，通常由地图当前可视范围决定。
 *
 * @param north 北边界（纬度最大值）
 * @param south 南边界（纬度最小值）
 * @param east  东边界（经度最大值）
 * @param west  西边界（经度最小值）
 * @author CH
 * @since 1.0.0
 */
public record Bounds(double north, double south, double east, double west) {
}
