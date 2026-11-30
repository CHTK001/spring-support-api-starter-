package com.chua.payment.support.service;

import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.exception.PaymentException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * 统一生成支付回调地址
 * @author CH
 * @since 4.0.0
 */
@Component
@RequiredArgsConstructor
public class PaymentCallbackUrlResolver {

    /**
     * 支付全局配置服务
     */
    private final PaymentGlobalConfigService paymentGlobalConfigService;

    /**
     * 解析支付通知地址
     *
     * @param requestNotifyUrl 请求方通知地址
     * @param channel 渠道
     * @param merchant 商户
     * @param orderNo 订单号
     * @return 解析出的支付通知地址
     */
    public String resolvePayNotifyUrl(String requestNotifyUrl, MerchantChannel channel, Merchant merchant, String orderNo) {
        if (StringUtils.hasText(requestNotifyUrl)) {
            return requestNotifyUrl;
        }
        if (channel != null && StringUtils.hasText(channel.getNotifyUrl())) {
            return channel.getNotifyUrl();
        }
        String merchantNotifyUrl = merchant != null ? merchant.getDefaultNotifyUrl() : null;
        if (StringUtils.hasText(merchantNotifyUrl)) {
            String baseUrl = normalizedBaseUrl();
            String resolvedUrl = resolveConfiguredUrl(merchantNotifyUrl, baseUrl);
            if (!isAbsoluteAddress(merchantNotifyUrl) && !StringUtils.hasText(baseUrl)) {
                throw new PaymentException("商户默认通知地址为相对路径，请先配置支付回调基址");
            }
            return resolvedUrl;
        }
        return defaultPayNotifyUrl(channel, merchant, orderNo);
    }

    /**
     * 解析商户配置的通知地址：完整地址直接使用，相对地址以支付回调基址为根。
     *
     * @param configuredUrl 配置中的通知地址
     * @return 可直接使用的通知地址；未配置回调基址时保留相对地址供配置展示
     */
    public String resolveConfiguredNotifyUrl(String configuredUrl) {
        return resolveConfiguredUrl(configuredUrl);
    }

    /**
     * 解析商户配置的地址：完整地址直接使用，相对地址以支付回调基址为根。
     *
     * @param configuredUrl 配置中的地址
     * @return 可直接使用的地址；未配置回调基址时保留相对地址供展示
     */
    public String resolveConfiguredUrl(String configuredUrl) {
        return resolveConfiguredUrl(configuredUrl, normalizedBaseUrl());
    }

    /** 读取当前支付通知基址，供列表转换等批量展示场景复用。 */
    public String paymentNotifyBaseUrl() {
        return normalizedBaseUrl();
    }

    /** 使用已读取的基址解析商户配置地址，避免列表每行重复查询全局配置。 */
    public String resolveConfiguredUrl(String configuredUrl, String baseUrl) {
        if (!StringUtils.hasText(configuredUrl)) {
            return null;
        }
        String value = configuredUrl.trim();
        if (isAbsoluteAddress(value)) {
            return value;
        }
        if (!StringUtils.hasText(baseUrl)) {
            return value;
        }
        return value.startsWith("/") ? baseUrl + value : baseUrl + "/" + value;
    }

    /**
     * 解析退款通知地址
     *
     * @param channel 渠道
     * @param merchantId 商户标识
     * @param refundNo 退款单号
     * @param fallbackNotifyUrl 降级通知地址
     * @return 解析出的退款通知地址
     */
    public String resolveRefundNotifyUrl(MerchantChannel channel, Long merchantId, String refundNo, String fallbackNotifyUrl) {
        return firstNonBlank(defaultRefundNotifyUrl(channel, merchantId, refundNo), fallbackNotifyUrl);
    }

    /**
     * 默认支付通知地址
     *
     * @param channel 渠道
     * @param merchant 商户
     * @param orderNo 订单号
     * @return 默认支付通知地址
     */
    public String defaultPayNotifyUrl(MerchantChannel channel, Merchant merchant, String orderNo) {
        if (channel == null || merchant == null || merchant.getId() == null || !StringUtils.hasText(orderNo)) {
            return null;
        }
        String baseUrl = normalizedBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            return null;
        }
        String channelType = upper(channel.getChannelType());
        if ("WECHAT".equals(channelType) || "EPAY".equals(channelType)) {
            return baseUrl + "/api/notify/wechat/pay/" + orderNo + "/" + merchant.getId();
        }
        if ("ALIPAY".equals(channelType)) {
            return baseUrl + "/api/notify/alipay/pay/" + orderNo + "/" + merchant.getId();
        }
        return null;
    }

    /**
     * 默认退款通知地址
     *
     * @param channel 渠道
     * @param merchantId 商户标识
     * @param refundNo 退款单号
     * @return 默认退款通知地址
     */
    public String defaultRefundNotifyUrl(MerchantChannel channel, Long merchantId, String refundNo) {
        if (channel == null || merchantId == null || !StringUtils.hasText(refundNo)) {
            return null;
        }
        String baseUrl = normalizedBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            return null;
        }
        if ("WECHAT".equals(upper(channel.getChannelType())) || "EPAY".equals(upper(channel.getChannelType()))) {
            return baseUrl + "/api/notify/wechat/refund/" + refundNo + "/" + merchantId;
        }
        return null;
    }

    /**
     * 默认钱包通知地址
     *
     * @param orderType 订单类型
     * @param orderNo 订单号
     * @return 默认钱包通知地址
     */
    public String defaultWalletNotifyUrl(String orderType, String orderNo) {
        if (!StringUtils.hasText(orderType) || !StringUtils.hasText(orderNo)) {
            return null;
        }
        String baseUrl = normalizedBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            return null;
        }
        return baseUrl
                + "/api/notify/wallet/"
                + orderType.trim().replace('-', '_').toLowerCase(Locale.ROOT)
                + "/"
                + orderNo;
    }

    /**
     * 默认微信支付分（先享后付）通知地址
     *
     * @param channelId 渠道标识
     * @param outOrderNo 出订单号
     * @return 默认微信支付分通知地址
     */
    public String defaultWechatPayScoreNotifyUrl(Long channelId, String outOrderNo) {
        if (channelId == null || !StringUtils.hasText(outOrderNo)) {
            return null;
        }
        String baseUrl = normalizedBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            return null;
        }
        return baseUrl + "/api/notify/wechat/payscore/" + channelId + "/" + outOrderNo;
    }

    /**
     * 规范化基础地址：去掉末尾多余的斜杠
     * @return 返回值
    */
    private String normalizedBaseUrl() {
        String baseUrl = paymentGlobalConfigService.getConfigEntity().getPaymentNotifyBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            return null;
        }
        baseUrl = baseUrl.trim();
        int schemeIndex = baseUrl.indexOf("://");
        int schemeEnd = schemeIndex >= 0 ? schemeIndex + 3 : 0;
        while (baseUrl.length() > schemeEnd && baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl;
    }

    /**
     * 返回第一个非空白值
     *
     * @param values 候选值
     * @return 第一个非空白值，全部为空时返回 null
     */
    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    /**
     * 转大写
     *
     * @param value 值
     * @return 转大写后的值
     */
    private String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    /** 判断地址是否含有 URI 协议或为协议相对地址。 */
    private boolean isAbsoluteAddress(String value) {
        if (value == null) {
            return false;
        }
        String address = value.trim();
        return address.startsWith("//") || address.matches("^[A-Za-z][A-Za-z0-9+.-]*:.*$");
    }
}
