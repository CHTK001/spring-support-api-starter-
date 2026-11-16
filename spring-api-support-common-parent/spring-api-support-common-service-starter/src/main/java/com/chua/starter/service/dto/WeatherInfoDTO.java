package com.chua.starter.service.dto;

/**
 * 天气信息 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的天气结果。字段名与原 Map 键
 * （city/cached/observedAt/temperatureC/humidity/wind/description/error）逐个保持一致，
 * 前端 JSON 契约不变。上游 wttr.in 返回的原始 JSON 仍是动态结构，解析阶段的
 * {@code Map} 属于协议适配中间态，不在此替换范围内。</p>
 *
 * @param city         城市名，取自请求参数，非空
 * @param cached       是否命中本地缓存
 * @param observedAt   观测时间戳（毫秒），取服务端当前时间
 * @param temperatureC 摄氏温度，上游不可用时为 null
 * @param humidity     相对湿度（百分比字符串，来自 wttr.in），上游不可用时为 null
 * @param wind         风速（km/h 字符串，来自 wttr.in），上游不可用时为 null
 * @param description  天气描述，上游不可用时为「暂不可用」
 * @param error        降级原因，仅在降级时非 null
 *
 * @since 4.0.0.42
 * @author CH
 */
public record WeatherInfoDTO(
        String city,
        boolean cached,
        Long observedAt,
        Double temperatureC,
        String humidity,
        String wind,
        String description,
        String error
) {

    /**
     * 返回「命中本地缓存」视图。
     *
     * <p>缓存中保存的是首次拉取结果（cached=false），命中缓存时用它派生一份
     * cached=true 的副本返回给调用方，避免把缓存条目本身改脏。</p>
     *
     * @return cached 置为 true 的新实例，其余字段保持不变
     */
    public WeatherInfoDTO asCached() {
        return new WeatherInfoDTO(city, true, observedAt, temperatureC, humidity, wind, description, error);
    }
}
