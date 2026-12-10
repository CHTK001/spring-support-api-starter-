package com.chua.payment.support.dto;

/**
 * 支付宝接入参数 DTO（平台默认值）。
 *
 * <p>保存语义：整个 {@code alipay} 为 {@code null} 表示不改动；字段为 {@code null}
 * 表示保持原值；字符串字段传空串表示清空，传非空表示覆盖（应用私钥落库前加密）。</p>
 *
 * @param appId             支付宝应用 APPID
 * @param privateKey        支付宝应用私钥（明文传入，服务端加密存储）
 * @param publicKey         支付宝公钥
 * @param sandbox           平台默认是否走沙箱网关
 * @param serverUrl         网关地址（留空按沙箱开关解析）
 * @param signType          签名类型（RSA2）
 * @param charset           报文字符集（UTF-8）
 * @param format            报文格式（json）
 * @param connectTimeout    连接超时毫秒
 * @param readTimeout       读取超时毫秒
 * @param keepAliveDuration 连接保活毫秒（上限 60000）
 * @author CH
 * @since 4.0.0.51
 */
public record AlipaySettingsDTO(
        String appId,
        String privateKey,
        String publicKey,
        Boolean sandbox,
        String serverUrl,
        String signType,
        String charset,
        String format,
        Integer connectTimeout,
        Integer readTimeout,
        Long keepAliveDuration) {
}
