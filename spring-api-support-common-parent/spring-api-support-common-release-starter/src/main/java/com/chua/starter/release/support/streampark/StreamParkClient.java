package com.chua.starter.release.support.streampark;

import com.chua.starter.release.support.config.ReleaseStreamParkProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * StreamPark Console HTTP 门户。
 *
 * <p>只负责连接与报文适配，不复制 StreamPark 的应用状态机；未配置或上游失败时返回可读降级结果。</p>
 */
@Component
public class StreamParkClient {

    private final ReleaseStreamParkProperties properties;
    private final HttpClient http;

    public StreamParkClient(ReleaseStreamParkProperties properties) {
        this.properties = properties;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public Map<String, Object> status() {
        if (!properties.configured()) {
            return result(false, "NOT_CONFIGURED", "未配置 StreamPark 地址");
        }
        Map<String, Object> out = result(true, "CONFIGURED", "已配置 StreamPark 地址");
        out.put("baseUrl", properties.getBaseUrl());
        out.put("reachable", false);
        try {
            HttpResponse<String> response = send("/api/health");
            out.put("httpStatus", response.statusCode());
            out.put("reachable", response.statusCode() >= 200 && response.statusCode() < 500);
            out.put("message", response.statusCode() < 400 ? "StreamPark 可访问" : "StreamPark 返回错误状态");
        } catch (Exception e) {
            out.put("message", "StreamPark 不可达: " + safeMessage(e));
        }
        return out;
    }

    public Map<String, Object> flinkApplications() {
        if (!properties.configured()) {
            return result(false, "NOT_CONFIGURED", "未配置 StreamPark 地址");
        }
        try {
            HttpResponse<String> response = send("/flink/app/list");
            Map<String, Object> out = result(response.statusCode() < 400, "UPSTREAM", "StreamPark 应用列表已返回");
            out.put("httpStatus", response.statusCode());
            out.put("body", response.body());
            return out;
        } catch (Exception e) {
            return result(false, "UNREACHABLE", "StreamPark 应用列表不可用: " + safeMessage(e));
        }
    }

    private HttpResponse<String> send(String path) throws Exception {
        String base = properties.getBaseUrl().replaceAll("/+$", "");
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create(base + path))
                .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
                .header("Accept", "application/json")
                .GET();
        if (!properties.getToken().isBlank()) {
            request.header("Authorization", "Bearer " + properties.getToken());
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static Map<String, Object> result(boolean ok, String code, String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", ok);
        out.put("code", code);
        out.put("message", message);
        return out;
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
