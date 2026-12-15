package com.chua.payment.support.support;

import java.util.regex.Pattern;

/**
 * 渠道报文密钥脱敏（订单详情「渠道报文」唯一出口）。
 *
 * <p>渠道请求/响应原文可能回显密钥类字段，展示前统一在此一处脱敏；
 * 新增敏感字段名只改 {@link #SENSITIVE}，禁止在各展示处各自拼接。</p>
 *
 * @author CH
 * @since 4.0.0
 */
public final class ChannelPayloadMasker {

    /** 敏感字段名（大小写不敏感匹配 JSON 键与连等式键值）。 */
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?i)\"(api_?key|api_?v3_?key|private_?key|public_?key|secret|token|password|sign|signature|nonce|mch_?key)\"\\s*:\\s*\"[^\"]*\"");
    private static final Pattern SENSITIVE_KV = Pattern.compile(
            "(?i)\\b(api_?key|api_?v3_?key|private_?key|public_?key|secret|token|password|sign|signature|nonce|mch_?key)\\s*=\\s*[^&\\s,;]+");
    private static final String MASK = "***";

    private ChannelPayloadMasker() {
    }

    /**
     * 脱敏渠道报文原文。
     *
     * @param payload 原文（可空）
     * @return 脱敏后文案；空入参返回空串
     */
    public static String mask(String payload) {
        if (payload == null || payload.isBlank()) {
            return "";
        }
        String maskedJson = SENSITIVE.matcher(payload)
                .replaceAll(m -> "\"" + m.group(1) + "\":\"" + MASK + "\"");
        return SENSITIVE_KV.matcher(maskedJson)
                .replaceAll(m -> m.group(1) + "=" + MASK);
    }
}
