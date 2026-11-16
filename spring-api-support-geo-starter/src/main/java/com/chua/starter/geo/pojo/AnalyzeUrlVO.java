package com.chua.starter.geo.pojo;

/**
 * 瓦片 URL 模板分析结果
 *
 * <p>替代原先以 {@code Map<String, Object>} 拼装的分析响应，字段名与顺序均沿用
 * 原 {@code put} 顺序：urlTemplate / hasX / hasY / hasZ / hasS。</p>
 *
 * @param urlTemplate 被分析的 URL 模板，原样回显
 * @param hasX        模板中是否包含 {x} 占位符
 * @param hasY        模板中是否包含 {y} 占位符
 * @param hasZ        模板中是否包含 {z} 占位符
 * @param hasS        模板中是否包含 {s} 占位符
 *
 * @since 1.0.0
 * @author CH
 */
public record AnalyzeUrlVO(
        String urlTemplate,
        boolean hasX,
        boolean hasY,
        boolean hasZ,
        boolean hasS
) {
}
