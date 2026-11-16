// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.service.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.client.ClientResponse;
import com.chua.common.support.network.client.HttpClientFactory;
import com.chua.starter.service.dto.WeatherInfoDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 天气接口。
 *
 * <p>基于公开 wttr.in 服务实现（无需 API key）。
 * 命中后本地缓存 10 分钟，避免重复外网请求。
 * 离线 / 超时时返回 {@code cached=false} + 兜底数据。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Tag(name = "天气接口")
@RestController
@RequestMapping("/v1/weather")
@Slf4j
public class WeatherController {

    /**
     * Wttr_基础
    */
    private static final String WTTR_BASE = "https://wttr.in/";
    /**
     * 缓存_ttl_ms
    */
    private static final long CACHE_TTL_MS = 10L * 60 * 1000;
    /**
     * 降级描述：上游不可用时展示给前端的固定文案
     */
    private static final String UNAVAILABLE_DESCRIPTION = "暂不可用";

    /**
     * 天气结果缓存，key 为小写城市名，value 为缓存条目；使用 ConcurrentHashMap 保证并发安全
     */
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    @Operation(summary = "根据 IP 定位获取当前天气")
    @GetMapping("address")
    /**
     * 获取天气
     *
     * @return 获取天气的结果
     */
    public ReturnResult<WeatherInfoDTO> getWeather() {
        return ReturnResult.ok(fetchWeather("beijing", null));
    }

    @Operation(summary = "根据城市获取天气")
    @GetMapping("city")
    /**
     * 获取天气bycity
     * @param city 城市名（拼音或英文）
     * @return 获取天气的结果
     */
    public ReturnResult<WeatherInfoDTO> getWeatherByCity(
            @RequestParam(value = "city", required = false) String city) {
        if (city == null || city.isBlank()) {
            return ReturnResult.error("城市名称不能为空");
        }
        return ReturnResult.ok(fetchWeather(city.trim(), null));
    }

    /**
     * 调用 wttr.in 拉取天气，命中本地缓存。
     *
     * @param city  城市名(拼音或英文,wttr.in 支持)
     * @param extra 预留扩展
     * @return 天气数据 {city, temperatureC, humidity, wind, description, observedAt, cached}
     */
    private WeatherInfoDTO fetchWeather(String city, Object extra) {
        String key = city.toLowerCase();
        CacheEntry cached = cache.get(key);
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.timestamp()) < CACHE_TTL_MS) {
            return cached.data().asCached();
        }

        try {
            String encoded = URLEncoder.encode(city, StandardCharsets.UTF_8);
            String url = WTTR_BASE + encoded + "?format=j1";
            ClientResponse resp = HttpClientFactory.of(url)
                    .header("User-Agent", "curl/8.0")
                    .accept("application/json")
                    .connectTimeout(3000)
                    .readTimeout(5000)
                    .get();
            if (resp.getStatusCode() != 200) {
                log.warn("wttr.in 返回非 200: status={}", resp.getStatusCode());
                return fallback(city, "上游服务异常 " + resp.getStatusCode());
            }

            WeatherInfoDTO parsed = parseWttrJson(resp.getBodyString(), city);
            cache.put(key, new CacheEntry(parsed, now));
            return parsed;
        } catch (Exception e) {
            log.warn("获取天气失败 city={} err={}", city, e.getMessage());
            return fallback(city, e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    /**
     * 解析wttrjson
     *
     * <p>wttr.in 的响应是运行时动态结构，此处的 {@code Map} 仅作为协议解析中间态，
     * 不对外暴露；返回值为固定结构的 {@link WeatherInfoDTO}。</p>
     *
     * @param json 上游返回的原始 JSON 文本
     * @param city 城市名，用于回填结果
     * @return 解析后的天气数据，缺失字段为 null
     */
    private WeatherInfoDTO parseWttrJson(String json, String city) {
        Double temperatureC = null;
        String humidity = null;
        String wind = null;
        String description = null;

        try {
            com.fasterxml.jackson.databind.ObjectMapper om =
                    new com.fasterxml.jackson.databind.ObjectMapper();
            Map<String, Object> root = om.readValue(json, Map.class);
            Object current = ((List<?>) root.get("current_condition")).get(0);
            Map<String, Object> cur = (Map<String, Object>) current;
            temperatureC = Double.parseDouble(cur.get("temp_C").toString());
            humidity = toStringOrNull(cur.get("humidity"));
            wind = toStringOrNull(cur.get("windspeedKmph"));
            Object descArr = cur.get("weatherDesc");
            if (descArr instanceof List<?> descList && !descList.isEmpty()) {
                Object first = descList.get(0);
                if (first instanceof Map<?, ?> descMap) {
                    description = toStringOrNull(descMap.get("value"));
                }
            }
        } catch (Exception e) {
            log.warn("解析 wttr.in JSON 失败: {}", e.getMessage());
        }
        return new WeatherInfoDTO(city, false, System.currentTimeMillis(),
                temperatureC, humidity, wind, description, null);
    }

    /**
     * 降级
     *
     * @param city city
     * @param reason ReasonML
     * @return 降级的结果
     */
    private WeatherInfoDTO fallback(String city, String reason) {
        return new WeatherInfoDTO(city, false, System.currentTimeMillis(),
                null, null, null, UNAVAILABLE_DESCRIPTION, reason);
    }

    /**
     * 将上游 JSON 中的可选值转为字符串
     *
     * @param value 上游字段值，允许为 null
     * @return 字符串形式；入参为 null 时返回 null
     */
    private String toStringOrNull(Object value) {
        return value == null ? null : value.toString();
    }

    /**
     * 天气缓存条目
     *
     * @param data      缓存的天气数据（cached 恒为 false，命中后由 {@link WeatherInfoDTO#asCached()} 置为 true）
     * @param timestamp 写入缓存时的毫秒时间戳，用于 TTL 判断
     */
    private record CacheEntry(WeatherInfoDTO data, long timestamp) {
    }
}
