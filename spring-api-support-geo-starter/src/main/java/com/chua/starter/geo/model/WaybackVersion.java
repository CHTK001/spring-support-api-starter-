package com.chua.starter.geo.model;

/**
 * Esri Wayback 历史影像版本信息。
 *
 * @param id      版本内部标识（itemtitle）
 * @param date    显示日期或标题
 * @param title   完整标题
 * @param layerId 层标识符（layeridentifier）
 * @author CH
 * @since 1.0.0
 */
public record WaybackVersion(String id, String date, String title, String layerId) {
}
