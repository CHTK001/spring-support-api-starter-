package com.chua.starter.geo.model;

/**
 * 瓦片坐标，表示一个瓦片的唯一位置。
 *
 * @param x X 轴瓦片索引
 * @param y Y 轴瓦片索引
 * @param z 缩放级别
 * @author CH
 * @since 1.0.0
 */
public record TileCoord(int x, int y, int z) {
}
