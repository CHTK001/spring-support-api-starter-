package com.chua.starter.release.support.streampark;

import com.chua.starter.discovery.support.service.DiscoveryAddressResolver;
import com.chua.starter.release.support.config.ReleaseStreamParkProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * StreamPark Console HTTP 门户。
 *
 * <p>只负责连接与报文适配，不复制 StreamPark 的应用状态机；未配置或上游失败时返回可读降级结果。</p>
 */
public class StreamParkClient {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String LIST_PATH = "/flink/app/list";

    private final ReleaseStreamParkProperties properties;
    private final HttpClient http;

    /**
     * 创建只读客户端；构造时不访问上游。
     *
     * @param properties 部署侧连接配置
     */
    public StreamParkClient(ReleaseStreamParkProperties properties) {
        this.properties = properties;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /**
     * 以一次只读应用查询验证连接、令牌及团队权限，不把首页 HTTP 200 当作 API 就绪。
     *
     * @return 真实连接状态，不包含令牌
     */
    public ConnectionStatus status() {
        return flinkApplications(new ApplicationQuery(1, 1, null)).connection();
    }

    /**
     * 查询配置团队的 Flink 应用；只返回展示字段，不透传上游配置、SQL 或凭据。
     *
     * @param query 分页与应用名称过滤条件
     * @return 上游分页或明确降级；失败时 total 为 null
     */
    public ApplicationPage flinkApplications(ApplicationQuery query) {
        ApplicationQuery normalized = query == null ? new ApplicationQuery(null, null, null) : query;
        if (!properties.configured()) {
            return unavailable(normalized, new ConnectionStatus(false, false, false,
                    "NOT_CONFIGURED", "尚未配置 StreamPark 连接，请联系管理员配置", "", 0));
        }
        URI base;
        try {
            String resolved = DiscoveryAddressResolver.resolve(properties.getBaseUrl());
            String address = resolved.split(",", 2)[0].trim();
            while (address.endsWith("/")) {
                address = address.substring(0, address.length() - 1);
            }
            base = URI.create(address);
            if (!("http".equalsIgnoreCase(base.getScheme()) || "https".equalsIgnoreCase(base.getScheme()))
                    || base.getHost() == null || base.getRawUserInfo() != null
                    || base.getRawQuery() != null || base.getRawFragment() != null) {
                throw new IllegalArgumentException("Invalid console address");
            }
        } catch (IllegalArgumentException e) {
            return unavailable(normalized, new ConnectionStatus(true, false, false,
                    "INVALID_CONFIGURATION", "StreamPark 地址无效或服务发现尚未解析，请联系管理员检查连接配置", "", 0));
        }
        String consoleUrl = base.toString();
        if (properties.getToken().isBlank()) {
            return unavailable(normalized, failure(consoleUrl, "TOKEN_NOT_CONFIGURED",
                    "尚未配置 StreamPark 访问令牌，请联系管理员配置", 0));
        }
        if (properties.getTeamId() <= 0) {
            return unavailable(normalized, failure(consoleUrl, "TEAM_NOT_CONFIGURED",
                    "尚未配置 StreamPark 团队，请联系管理员配置", 0));
        }

        try {
            String form = "teamId=" + properties.getTeamId()
                    + "&pageNum=" + normalized.pageNum() + "&pageSize=" + normalized.pageSize()
                    + "&jobName=" + URLEncoder.encode(normalized.jobName(), StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(consoleUrl + LIST_PATH))
                    .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .header("Authorization", properties.getToken())
                    .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status == 401 || status == 403) {
                return unavailable(normalized, failure(consoleUrl, "AUTH_REJECTED",
                        "StreamPark 拒绝访问，请检查令牌及团队的应用查看权限", status));
            }
            if (status >= 300 && status < 400) {
                return unavailable(normalized, failure(consoleUrl, "REDIRECTED",
                        "StreamPark 接口发生跳转，请检查控制台地址及登录配置", status));
            }
            if (status < 200 || status >= 300) {
                return unavailable(normalized, failure(consoleUrl, status == 404 ? "API_NOT_FOUND" : "UPSTREAM_ERROR",
                        status == 404 ? "StreamPark 应用接口不存在，请检查版本及控制台路径" : "StreamPark 服务返回错误，请稍后重试", status));
            }
            JsonNode envelope;
            try {
                envelope = JSON.readTree(response.body());
            } catch (IOException e) {
                return unavailable(normalized, failure(consoleUrl, "INVALID_RESPONSE",
                        "StreamPark 未返回有效的应用数据，请检查控制台路径及版本", status));
            }
            if (envelope == null || !envelope.isObject()) {
                return unavailable(normalized, failure(consoleUrl, "INVALID_RESPONSE", "StreamPark 返回的数据格式不受支持", status));
            }
            int businessCode = envelope.path("code").asInt(-1);
            if (businessCode == 401 || businessCode == 403) {
                return unavailable(normalized, failure(consoleUrl, "AUTH_REJECTED",
                        "StreamPark 拒绝访问，请检查令牌及团队的应用查看权限", status));
            }
            if (businessCode != 200 || !"success".equals(envelope.path("status").asText(""))) {
                return unavailable(normalized, failure(consoleUrl, "UPSTREAM_ERROR", "StreamPark 未能完成应用查询，请检查权限或上游服务", status));
            }
            JsonNode data = envelope.path("data");
            JsonNode rows = data.path("records");
            long total = data.path("total").asLong(-1);
            if (!rows.isArray() || total < 0 || rows.size() > normalized.pageSize()) {
                return unavailable(normalized, failure(consoleUrl, "INVALID_RESPONSE", "StreamPark 返回的分页格式不受支持", status));
            }
            List<ApplicationSummary> applications = new ArrayList<>(rows.size());
            for (JsonNode row : rows) {
                if (!row.isObject()) {
                    return unavailable(normalized, failure(consoleUrl, "INVALID_RESPONSE", "StreamPark 返回的应用记录格式不受支持", status));
                }
                applications.add(new ApplicationSummary(text(row, "id"), text(row, "jobName"), text(row, "projectName"),
                        row.path("state").isIntegralNumber() ? row.path("state").intValue() : null,
                        text(row, "flinkVersion")));
            }
            return new ApplicationPage(new ConnectionStatus(true, true, true, "CONNECTED", "StreamPark 应用接口已连接",
                    consoleUrl, status), applications, total, normalized.pageNum(), normalized.pageSize());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return unavailable(normalized, failure(consoleUrl, "CANCELLED", "StreamPark 查询已中止，可重新读取", 0));
        } catch (HttpTimeoutException e) {
            return unavailable(normalized, failure(consoleUrl, "TIMEOUT", "StreamPark 响应超时，请稍后重试", 0));
        } catch (IOException e) {
            return unavailable(normalized, failure(consoleUrl, "UNREACHABLE", "无法连接 StreamPark，请检查服务地址与网络", 0));
        } catch (IllegalArgumentException e) {
            return unavailable(normalized, failure(consoleUrl, "INVALID_CONFIGURATION", "StreamPark 连接配置无效，请联系管理员检查", 0));
        }
    }

    private static String text(JsonNode row, String field) {
        JsonNode value = row.path(field);
        return value.isValueNode() && !value.isNull() ? value.asText() : "";
    }

    private static ApplicationPage unavailable(ApplicationQuery query, ConnectionStatus connection) {
        return new ApplicationPage(connection, List.of(), null, query.pageNum(), query.pageSize());
    }

    private static ConnectionStatus failure(String consoleUrl, String code, String message, int httpStatus) {
        return new ConnectionStatus(true, httpStatus > 0, false, code, message, consoleUrl, httpStatus);
    }

    /** 连接状态：reachable 仅表示收到 HTTP 响应，ready 才表示鉴权和应用查询成功。 */
    public record ConnectionStatus(boolean configured, boolean reachable, boolean ready,
                                   String code, String message, String consoleUrl, int httpStatus) {
    }

    /** 应用只读展示投影；id 仅供前端作为 key，不作为名称展示。 */
    public record ApplicationSummary(String id, String jobName, String projectName, Integer state, String flinkVersion) {
    }

    /** 分页结果；失败时 total=null，区别于真实空列表。 */
    public record ApplicationPage(ConnectionStatus connection, List<ApplicationSummary> records,
                                  Long total, int pageNum, int pageSize) {
        public ApplicationPage {
            records = List.copyOf(records);
        }
    }

    /** 分页查询参数，默认第 1 页 / 20 条，每页最多 100 条。 */
    public record ApplicationQuery(Integer pageNum, Integer pageSize, String jobName) {
        public ApplicationQuery {
            pageNum = pageNum == null ? 1 : Math.max(1, pageNum);
            pageSize = pageSize == null ? 20 : Math.max(1, Math.min(100, pageSize));
            jobName = jobName == null ? "" : jobName.trim();
        }
    }
}
