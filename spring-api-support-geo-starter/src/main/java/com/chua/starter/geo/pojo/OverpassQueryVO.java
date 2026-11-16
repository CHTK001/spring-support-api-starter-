package com.chua.starter.geo.pojo;

/**
 * Overpass 查询结果统计
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的查询响应，组件顺序沿用原
 * {@code put} 顺序：elementCount / estimateSizeMb / format。前端
 * {@code osmQuery} 只读取前两个字段，{@code format} 为兼容保留。</p>
 *
 * @param elementCount  查询到的元素数量
 * @param estimateSizeMb 预估数据大小，已格式化为两位小数的字符串（保留原样，避免精度口径变化）
 * @param format        请求的导出格式，原样回显
 *
 * @since 1.0.0
 * @author CH
 */
public record OverpassQueryVO(
        long elementCount,
        String estimateSizeMb,
        String format
) {
}
