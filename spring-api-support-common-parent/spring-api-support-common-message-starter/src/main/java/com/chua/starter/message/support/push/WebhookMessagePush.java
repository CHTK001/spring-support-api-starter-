package com.chua.starter.message.support.push;

import com.chua.common.support.lang.json.Json;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.spi.annotations.SpiDescribe;
import com.chua.common.support.spi.annotations.SpiParam;
import com.chua.common.support.task.message.MessagePush;
import com.chua.common.support.task.message.MessageRequest;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.common.support.task.message.TemplateInfo;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.http.ChannelHttp;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Webhook（HTTP Hook）推送渠道（SPI 标识 {@code hook}）。
 *
 * <p>把消息以 JSON POST 到目标地址，适用于对接外部系统/机器人/自建回调服务。
 * 目标地址优先级：{@code extra.endpoint} → {@code extra.url} → {@code to}（当 {@code to}
 * 本身是 http(s) 地址时）。可选能力：</p>
 * <ul>
 *   <li>{@code extra.secret}：非空时计算 HMAC-SHA256 并带 {@code X-Message-Signature: sha256=<hex>}；</li>
 *   <li>{@code extra.timeoutSeconds}：单次请求超时秒数，缺省 10。</li>
 * </ul>
 *
 * <p>非 2xx 视为失败（不抛出），网络异常同样返回失败，不影响其它渠道。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Spi("hook")
@SpiDescribe(
        value = "Webhook 推送",
        type = "HOOK",
        desc = "把消息以 JSON POST 到目标地址，支持 HMAC-SHA256 签名",
        optional = {
                @SpiParam(value = "hook.endpoint", desc = "回调地址（也可用 to 直接传 URL）", type = "String"),
                @SpiParam(value = "hook.secret", desc = "签名密钥，非空时带 X-Message-Signature", type = "String")
        }
)
@Slf4j
public class WebhookMessagePush implements MessagePush {

    /**
     * 渠道标识。
     */
    public static final String PROVIDER = "hook";

    /**
     * 签名请求头。
     */
    private static final String SIGNATURE_HEADER = "X-Message-Signature";

    /**
     * 缺省超时（秒）。
     */
    private static final int DEFAULT_TIMEOUT_SECONDS = 10;

    /**
     * 获取渠道标识。
     *
     * @return 恒为 {@code hook}
     */
    @Override
    public String getProvider() {
        return PROVIDER;
    }

    /**
     * 以 JSON POST 投递到 Webhook 地址。
     *
     * @param request 消息请求
     * @return 投递结果
     */
    @Override
    public MessageResponse send(MessageRequest request) {
        String url = resolveUrl(request);
        if (StringUtils.isBlank(url)) {
            return MessageResponse.failure("Webhook 地址不能为空（to 传 http(s) 地址，或 extra.endpoint）");
        }
        long start = System.currentTimeMillis();
        String messageId = UUID.randomUUID().toString();
        Map<String, Object> extra = request.getExtra();
        Map<String, Object> body = new LinkedHashMap<>(8);
        body.put("messageId", messageId);
        body.put("to", request.getTo());
        body.put("subject", request.getSubject());
        body.put("content", request.getContent());
        body.put("contentType", request.getContentType());
        body.put("timestamp", System.currentTimeMillis());
        if (extra != null && extra.get("data") != null) {
            body.put("data", extra.get("data"));
        }
        String payload = Json.toJson(body);
        Map<String, String> headers = new LinkedHashMap<>(2);
        headers.put("Content-Type", "application/json;charset=UTF-8");
        String secret = extra == null ? null : asString(extra.get("secret"));
        if (StringUtils.isNotBlank(secret)) {
            String signature = hmacSha256Hex(secret, payload);
            if (signature != null) {
                headers.put(SIGNATURE_HEADER, "sha256=" + signature);
            }
        }
        try {
            HttpResponse<String> response = ChannelHttp.postRaw(url, payload, headers,
                    Duration.ofSeconds(timeoutSeconds(extra)));
            int status = response == null ? -1 : response.statusCode();
            if (status >= 200 && status < 300) {
                return MessageResponse.builder()
                        .success(true)
                        .messageId(messageId)
                        .durationMillis(System.currentTimeMillis() - start)
                        .build();
            }
            log.warn("[message] webhook 返回非 2xx: url={}, status={}, body={}", url, status,
                    response == null ? null : abbreviate(response.body()));
            return MessageResponse.failure("Webhook 返回 HTTP " + status);
        } catch (Exception e) {
            log.error("[message] webhook 投递失败: url={}", url, e);
            return MessageResponse.failure(e.getMessage());
        }
    }

    /**
     * 模板类能力不适用于 Webhook。
     *
     * @return 空列表
     */
    @Override
    public List<TemplateInfo> listTemplates() {
        return Collections.emptyList();
    }

    /**
     * 模板类能力不适用于 Webhook。
     *
     * @param templateId 模板标识
     * @return 恒为 {@code null}
     */
    @Override
    public TemplateInfo getTemplate(String templateId) {
        return null;
    }

    /**
     * 解析回调地址：extra.endpoint → extra.url → to（http(s)）。
     *
     * @param request 消息请求
     * @return 回调地址；解析不到返回 {@code null}
     */
    private String resolveUrl(MessageRequest request) {
        Map<String, Object> extra = request.getExtra();
        if (extra != null) {
            String endpoint = asString(extra.get("endpoint"));
            if (StringUtils.isNotBlank(endpoint)) {
                return endpoint.trim();
            }
            String url = asString(extra.get("url"));
            if (StringUtils.isNotBlank(url)) {
                return url.trim();
            }
        }
        String to = request.getTo();
        if (StringUtils.isNotBlank(to)) {
            String trimmed = to.trim().toLowerCase(java.util.Locale.ROOT);
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return to.trim();
            }
        }
        return null;
    }

    /**
     * 取超时秒数。
     *
     * @param extra 扩展参数
     * @return 超时秒数，缺省 10
     */
    private int timeoutSeconds(Map<String, Object> extra) {
        if (extra == null) {
            return DEFAULT_TIMEOUT_SECONDS;
        }
        Object value = extra.get("timeoutSeconds");
        if (value instanceof Number number) {
            int seconds = number.intValue();
            return seconds > 0 ? seconds : DEFAULT_TIMEOUT_SECONDS;
        }
        return DEFAULT_TIMEOUT_SECONDS;
    }

    /**
     * 计算 HMAC-SHA256 十六进制摘要；算法不可用时返回 {@code null}（不中断投递）。
     *
     * @param secret  密钥
     * @param payload 载荷
     * @return 十六进制摘要；计算失败返回 {@code null}
     */
    private String hmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            log.warn("[message] webhook 签名计算失败，将不带签名投递: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 对象转字符串（null 安全）。
     *
     * @param value 值
     * @return 字符串；null 返回 null
     */
    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 截断日志响应体，避免刷屏。
     *
     * @param body 响应体
     * @return 截断后的文本
     */
    private String abbreviate(String body) {
        if (body == null) {
            return null;
        }
        return body.length() <= 512 ? body : body.substring(0, 512) + "...";
    }
}
