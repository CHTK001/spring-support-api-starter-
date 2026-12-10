package com.chua.payment.support.configuration;

import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.PaymentGlobalConfig;
import com.chua.payment.support.service.PaymentGlobalConfigService;
import com.chua.starter.aliyun.support.properties.AliyunAlipayProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付宝接入参数的平台默认值解析器。
 *
 * <p>支付宝客户端属性由「渠道配置」组装，渠道没填的项按以下顺序回落：
 * 渠道字段 → 渠道扩展配置（{@code extConfig}） → 全局配置（支付配置页「支付宝接入参数」）。
 * 凭据与网关只做「渠道优先、平台兜底」，不会覆盖渠道显式填写的值；沙箱开关只在
 * 渠道未声明 {@code sandboxMode} 时跟随平台默认，避免把生产渠道静默切到沙箱。</p>
 *
 * <p>全局配置读取失败时整体跳过回落（返回渠道原值），不得让支付链路因配置读不到而中断。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
@RequiredArgsConstructor
public class AlipayPlatformSettings {

    /**
     * 支付全局配置服务
     */
    private final PaymentGlobalConfigService paymentGlobalConfigService;
    /**
     * 支付敏感字段加解密服务
     */
    private final PaymentCipherService paymentCipherService;
    /**
     * JSON 序列化器（解析渠道扩展配置）
     */
    private final ObjectMapper objectMapper;

    /**
     * 平台默认凭据快照：只暴露「私钥是否已配置」，不返回私钥密文或明文。
     *
     * @param appId                平台默认 APPID
     * @param alipayPublicKey      平台默认支付宝公钥
     * @param privateKeyConfigured 平台默认应用私钥是否已配置
     * @author CH
     * @since 4.0.0.51
     */
    public record PlatformDefaults(String appId, String alipayPublicKey, boolean privateKeyConfigured) {
    }

    /**
     * 读取平台默认凭据快照，用于渠道启用时的必填校验回落。
     *
     * @return 平台默认凭据快照（未配置时字段为空）
     */
    public PlatformDefaults defaultsSnapshot() {
        PaymentGlobalConfig config = readConfig();
        if (config == null) {
            return new PlatformDefaults(null, null, false);
        }
        return new PlatformDefaults(
                trimToNull(config.getAlipayAppId()),
                trimToNull(config.getAlipayPublicKey()),
                StringUtils.hasText(config.getAlipayPrivateKey()));
    }

    /**
     * 用平台默认值补齐支付宝客户端属性。
     *
     * @param properties 已按渠道组装的客户端属性
     * @param channel    渠道（可为空，为空时不处理沙箱开关）
     */
    public void applyDefaults(AliyunAlipayProperties properties, MerchantChannel channel) {
        if (properties == null) {
            return;
        }
        PaymentGlobalConfig config = readConfig();
        if (config == null) {
            return;
        }
        if (!StringUtils.hasText(properties.getAppId())) {
            properties.setAppId(trimToNull(config.getAlipayAppId()));
        }
        if (!StringUtils.hasText(properties.getPrivateKey())) {
            properties.setPrivateKey(decryptQuietly(config.getAlipayPrivateKey()));
        }
        if (!StringUtils.hasText(properties.getAlipayPublicKey())) {
            properties.setAlipayPublicKey(trimToNull(config.getAlipayPublicKey()));
        }
        if (!StringUtils.hasText(properties.getServerUrl())) {
            properties.setServerUrl(trimToNull(config.getAlipayServerUrl()));
        }

        Map<String, Object> extConfig = parseExtConfig(channel);
        if (!extConfig.containsKey("signType") && StringUtils.hasText(config.getAlipaySignType())) {
            properties.setSignType(config.getAlipaySignType().trim());
        }
        if (!extConfig.containsKey("charset") && StringUtils.hasText(config.getAlipayCharset())) {
            properties.setCharset(config.getAlipayCharset().trim());
        }
        if (!extConfig.containsKey("format") && StringUtils.hasText(config.getAlipayFormat())) {
            properties.setFormat(config.getAlipayFormat().trim());
        }
        if (!extConfig.containsKey("connectTimeout") && config.getAlipayConnectTimeout() != null) {
            properties.setConnectTimeout(config.getAlipayConnectTimeout());
        }
        if (!extConfig.containsKey("readTimeout") && config.getAlipayReadTimeout() != null) {
            properties.setReadTimeout(config.getAlipayReadTimeout());
        }
        if (!extConfig.containsKey("keepAliveDuration") && config.getAlipayKeepAliveDuration() != null) {
            properties.setKeepAliveDuration(config.getAlipayKeepAliveDuration());
        }
        if (channel != null && channel.getSandboxMode() == null
                && config.getAlipaySandbox() != null && config.getAlipaySandbox()) {
            properties.setSandbox(true);
        }
    }

    /**
     * 读取全局配置，异常时返回 {@code null}（按不回落处理）。
     *
     * @return 全局配置实体
     */
    private PaymentGlobalConfig readConfig() {
        try {
            return paymentGlobalConfigService.getConfigEntity();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 解密应用私钥，密钥不可用时返回 {@code null}。
     *
     * @param encryptedKey 加密后的私钥
     * @return 明文私钥
     */
    private String decryptQuietly(String encryptedKey) {
        if (!StringUtils.hasText(encryptedKey)) {
            return null;
        }
        try {
            return paymentCipherService.decrypt(encryptedKey);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 解析渠道扩展配置，格式错误时返回空映射。
     *
     * @param channel 渠道
     * @return 扩展配置
     */
    private Map<String, Object> parseExtConfig(MerchantChannel channel) {
        String text = channel == null ? null : channel.getExtConfig();
        if (!StringUtils.hasText(text)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(text, new TypeReference<LinkedHashMap<String, Object>>() {
            });
            return parsed == null ? new LinkedHashMap<>() : parsed;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    /**
     * 去空白，空串归一为 {@code null}。
     *
     * @param value 原值
     * @return 归一后的值
     */
    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
