package com.chua.payment.support.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 待支付订单二维码配置。
 *
 * <pre>{@code
 * plugin:
 *   payment:
 *     qrcode:
 *       base-url: http://127.0.0.1:19127   # 钱包扫码确认地址的对外前缀，缺省时用请求上下文推导
 *       ttl-seconds: 300                    # 钱包一次性扫码令牌有效期
 * }</pre>
 *
 * @author CH
 * @since 4.0.0.51
 */
@ConfigurationProperties(prefix = "plugin.payment.qrcode")
public class PaymentQrCodeProperties {

    /**
     * 钱包扫码确认地址的对外前缀。
     */
    private String baseUrl;

    /**
     * 钱包一次性扫码令牌有效期（秒）。
     */
    private long ttlSeconds = 300L;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(long ttlSeconds) {
        this.ttlSeconds = ttlSeconds > 0 ? ttlSeconds : 300L;
    }
}
