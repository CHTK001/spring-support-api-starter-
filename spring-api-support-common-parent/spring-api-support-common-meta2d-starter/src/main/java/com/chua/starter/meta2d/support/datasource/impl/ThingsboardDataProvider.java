package com.chua.starter.meta2d.support.datasource.impl;

import com.chua.common.support.lang.json.Json;
import com.chua.common.support.network.client.ClientResponse;
import com.chua.common.support.network.client.HttpClientFactory;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProvider;
import com.chua.starter.meta2d.support.datasource.Meta2dDatasourceException;
import com.chua.starter.meta2d.support.datasource.Meta2dRpcResult;
import com.chua.starter.meta2d.support.datasource.Meta2dTelemetryPoint;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * ThingsBoard 数据面。
 *
 * <p>两个端点（ThingsBoard 3.x/4.x 稳定 REST 面）：</p>
 * <ul>
 *   <li>读遥测：{@code GET /api/plugins/telemetry/DEVICE/{deviceId}/values/timeseries}；
 *       不传 keys 时返回该设备全部键名的最新值；</li>
 *   <li>下发 RPC：{@code POST /api/rpc/oneway/{deviceId}}，body 为
 *       {@code {"method":"...","params":{...}}}，成功回 200 空体。</li>
 * </ul>
 *
 * <p><b>鉴权只能是用户 JWT</b>：设备 access token 只能推送遥测与读写自身属性，
 * 对上面两个端点一律 401/403。所以台账只存一列用户令牌，
 * 过期（默认约 2.5 小时）时接口回可读提示而不是伪装成功。</p>
 *
 * <p>本实现不做缓存与长连接：画布刷新频率由前端轮询控制，
 * 服务端每次请求直连，保证「看到的值就是当前值」。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
public class ThingsboardDataProvider implements Meta2dDataProvider {

    /** 数据源类型名，与 {@code meta2d_datasource_type} 对应 */
    public static final String TYPE = "thingsboard";

    /** 连接超时（毫秒） */
    private static final long CONNECT_TIMEOUT = 5000L;

    /** 读超时（毫秒） */
    private static final long READ_TIMEOUT = 10000L;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Meta2dTelemetryPoint> telemetry(Meta2dDatasource datasource) {        String baseUrl = requireBaseUrl(datasource);
        String deviceId = requireDeviceId(datasource);
        String token = requireToken(datasource);
        ClientResponse response;
        try {
            response = HttpClientFactory.of(baseUrl)
                    .path("/api/plugins/telemetry/DEVICE/" + deviceId + "/values/timeseries")
                    .header("X-Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .connectTimeout(CONNECT_TIMEOUT)
                    .readTimeout(READ_TIMEOUT)
                    .get();
        } catch (RuntimeException e) {
            throw new Meta2dDatasourceException("连接 ThingsBoard 失败：" + e.getMessage(), e);
        }
        int status = response.getStatusCode();
        String body = response.getBodyString();
        if (status == 401 || status == 403) {
            throw new Meta2dDatasourceException(
                    "ThingsBoard 鉴权失败（HTTP " + status + "）：请重新获取用户 JWT，设备访问令牌无法读取遥测");
        }
        if (status < 200 || status >= 300) {
            throw new Meta2dDatasourceException(
                    "ThingsBoard 返回 HTTP " + status + "：" + abbreviate(body));
        }
        Map<String, Object> payload;
        try {
            // 显式类型参数：直接接 Map.class 会被推断成裸 Map，再赋给 Map<String,Object> 编译不过。
            payload = Json.<Map<String, Object>>fromJson(body, Map.class);
        } catch (RuntimeException e) {
            throw new Meta2dDatasourceException("解析 ThingsBoard 遥测响应失败：" + abbreviate(body), e);
        }
        if (payload == null || payload.isEmpty()) {
            return List.of();
        }
        List<Meta2dTelemetryPoint> points = new ArrayList<>(payload.size());
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            // 形状：{"temperature":[{"ts":1730000000000,"value":"23.5"}]}，取数组首项即最新值。
            String value = null;
            String timestamp = null;
            Object raw = entry.getValue();
            if (raw instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> latest) {
                Object v = latest.get("value");
                value = v == null ? null : String.valueOf(v);
                Object ts = latest.get("ts");
                if (ts instanceof Number number) {
                    timestamp = String.valueOf(number.longValue());
                }
            }
            points.add(new Meta2dTelemetryPoint(entry.getKey(), entry.getKey(), value, null, timestamp));
        }
        points.sort(Comparator.comparing(Meta2dTelemetryPoint::key,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return points;
    }

    @Override
    public Meta2dRpcResult rpc(Meta2dDatasource datasource, String method, Object params) {
        String baseUrl = requireBaseUrl(datasource);
        String deviceId = requireDeviceId(datasource);
        String token = requireToken(datasource);
        if (method == null || method.isBlank()) {
            throw new Meta2dDatasourceException("RPC 方法名不能为空");
        }
        Map<String, Object> payload = Map.of(
                "method", method,
                "params", params == null ? Map.of() : params);
        ClientResponse response;
        try {
            response = HttpClientFactory.of(baseUrl)
                    .path("/api/rpc/oneway/" + deviceId)
                    .header("X-Authorization", "Bearer " + token)
                    .json()
                    .body(payload)
                    .connectTimeout(CONNECT_TIMEOUT)
                    .readTimeout(READ_TIMEOUT)
                    .post();
        } catch (RuntimeException e) {
            throw new Meta2dDatasourceException("下发 ThingsBoard RPC 失败：" + e.getMessage(), e);
        }
        int status = response.getStatusCode();
        String body = response.getBodyString();
        if (status == 401 || status == 403) {
            return Meta2dRpcResult.fail(
                    "ThingsBoard 鉴权失败（HTTP " + status + "）：请重新获取用户 JWT", body);
        }
        if (status < 200 || status >= 300) {
            return Meta2dRpcResult.fail("ThingsBoard 返回 HTTP " + status + "：" + abbreviate(body), body);
        }
        return Meta2dRpcResult.ok(body);
    }

    /**
     * 校验并归一服务地址（去掉结尾斜杠，避免拼出双斜杠路径）。
     *
     * @param datasource 数据源台账行
     * @return 归一后的 baseUrl
     */
    private String requireBaseUrl(Meta2dDatasource datasource) {
        String baseUrl = datasource.getMeta2dDatasourceBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new Meta2dDatasourceException("数据源未配置 ThingsBoard 地址");
        }
        String normalized = baseUrl.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    /**
     * 校验设备 ID。
     *
     * @param datasource 数据源台账行
     * @return 设备 UUID
     */
    private String requireDeviceId(Meta2dDatasource datasource) {
        String deviceId = datasource.getMeta2dDatasourceDeviceId();
        if (deviceId == null || deviceId.isBlank()) {
            throw new Meta2dDatasourceException("数据源未配置 ThingsBoard 设备 ID");
        }
        return deviceId.trim();
    }

    /**
     * 校验用户 JWT。
     *
     * @param datasource 数据源台账行
     * @return 令牌原文
     */
    private String requireToken(Meta2dDatasource datasource) {
        String token = datasource.getMeta2dDatasourceToken();
        if (token == null || token.isBlank()) {
            throw new Meta2dDatasourceException("数据源未配置 ThingsBoard 用户 JWT（设备访问令牌不能读取遥测）");
        }
        return token.trim();
    }

    /**
     * 截断响应体，避免把整段 HTML 塞进错误提示。
     *
     * @param body 响应体
     * @return 最多 200 字符的摘要
     */
    private String abbreviate(String body) {
        if (body == null) {
            return "";
        }
        String trimmed = body.trim();
        return trimmed.length() <= 200 ? trimmed : trimmed.substring(0, 200) + "…";
    }
}
