package com.chua.starter.meta2d.support.datasource;

/**
 * 一个遥测点（键 / 名称 / 值 / 单位 / 时间）。
 *
 * <p>值统一用字符串承载：设备侧有风向、天气现象这类非数值指标，
 * 统一成数字会丢信息。需要参与运算的属性（如 progress）由前端按绑定映射换算。</p>
 *
 * @param key       数据点标识，与 {@code meta2d_binding_key} 对应
 * @param name      显示名，缺失时前端回落 key
 * @param value     读数原文
 * @param unit      单位，无单位时为 null
 * @param timestamp 数据时间（ISO-8601 字符串），未知时为 null
 * @since 4.0.0.51
 * @author CH
 */
public record Meta2dTelemetryPoint(
        String key,
        String name,
        String value,
        String unit,
        String timestamp) {
}
