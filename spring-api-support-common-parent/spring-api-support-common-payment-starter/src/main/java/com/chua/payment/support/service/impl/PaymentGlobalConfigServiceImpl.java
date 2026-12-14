package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.configuration.PaymentCallbackProperties;
import com.chua.payment.support.configuration.PaymentCipherService;
import com.chua.payment.support.dto.AlipaySettingsDTO;
import com.chua.payment.support.dto.PaymentGlobalConfigDTO;
import com.chua.payment.support.entity.PaymentGlobalConfig;
import com.chua.payment.support.mapper.PaymentGlobalConfigMapper;
import com.chua.payment.support.service.PaymentGlobalConfigService;
import com.chua.payment.support.vo.AlipaySettingsVO;
import com.chua.payment.support.vo.PaymentGlobalConfigVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 支付全局配置服务实现，管理系统级支付参数（回调地址、超时等）。
 *
 * @author CH
 * @since 4.0.0.50
 */
@Service
@RequiredArgsConstructor
public class PaymentGlobalConfigServiceImpl implements PaymentGlobalConfigService {

    /**
     * 默认配置键
     */
    private static final String DEFAULT_KEY = "DEFAULT";

    /**
     * 支付全局配置映射器
     */
    private final PaymentGlobalConfigMapper paymentGlobalConfigMapper;
    /**
     * 支付回调地址配置属性
     */
    private final PaymentCallbackProperties paymentCallbackProperties;
    /**
     * 支付敏感字段加解密服务（应用私钥加密存储）
     */
    private final PaymentCipherService paymentCipherService;

    @Override
    /**
     * 获取支付全局配置
     * @return 返回值
    */
    public PaymentGlobalConfigVO getConfig() {
        return toVO(getConfigEntity());
    }

    @Override
    /**
     * 获取支付全局配置实体
     * @return 返回值
    */
    public PaymentGlobalConfig getConfigEntity() {
        PaymentGlobalConfig entity = paymentGlobalConfigMapper.selectOne(new LambdaQueryWrapper<PaymentGlobalConfig>()
                .eq(PaymentGlobalConfig::getConfigKey, DEFAULT_KEY)
                .last("limit 1"));
        if (entity != null) {
            return entity;
        }
        PaymentGlobalConfig fallback = new PaymentGlobalConfig();
        fallback.setConfigKey(DEFAULT_KEY);
        fallback.setPaymentNotifyBaseUrl(paymentCallbackProperties.getBaseUrl());
        fallback.setPaymentCallbackPathTemplate("/{orderNo}/{merchantId}");
        fallback.setPaymentAutoRefreshSeconds(60);
        fallback.setCouponDeductWithdrawable(true);
        fallback.setPaymentAmountAlwaysVisible(false);
        fallback.setPrepayEnabled(false);
        fallback.setPrepayRemainThreshold(new java.math.BigDecimal("0.2000"));
        fallback.setWithdrawMode(com.chua.payment.support.enums.WithdrawMode.BOTH.name());
        fallback.setWithdrawSingleLimit(new java.math.BigDecimal("50.00"));
        fallback.setWithdrawDailyLimit(new java.math.BigDecimal("200.00"));
        fallback.setMemberRepeatPurchase(false);
        return fallback;
    }

    @Override
    /**
     * 保存或更新支付全局配置
     * @param dto 参数
     * @return 返回值
    */
    public PaymentGlobalConfigVO saveOrUpdate(PaymentGlobalConfigDTO dto) {
        PaymentGlobalConfig entity = paymentGlobalConfigMapper.selectOne(new LambdaQueryWrapper<PaymentGlobalConfig>()
                .eq(PaymentGlobalConfig::getConfigKey, DEFAULT_KEY)
                .last("limit 1"));
        if (entity == null) {
            entity = new PaymentGlobalConfig();
            entity.setConfigKey(DEFAULT_KEY);
        }
        entity.setPaymentNotifyBaseUrl(dto.paymentNotifyBaseUrl());
        entity.setPaymentReturnUrl(dto.paymentReturnUrl());
        entity.setPaymentCallbackPathTemplate(StringUtils.hasText(dto.paymentCallbackPathTemplate())
                ? dto.paymentCallbackPathTemplate()
                : "/{orderNo}/{merchantId}");
        entity.setPaymentAutoRefreshSeconds(dto.paymentAutoRefreshSeconds() != null ? dto.paymentAutoRefreshSeconds() : 60);
        entity.setCouponDeductWithdrawable(dto.couponDeductWithdrawable());
        entity.setPaymentAmountAlwaysVisible(dto.paymentAmountAlwaysVisible() != null ? dto.paymentAmountAlwaysVisible() : false);
        applyAlipaySettings(entity, dto.alipay());
        if (dto.prepayEnabled() != null) {
            entity.setPrepayEnabled(dto.prepayEnabled());
        }
        if (dto.prepayRemainThreshold() != null) {
            java.math.BigDecimal threshold = dto.prepayRemainThreshold();
            if (threshold.compareTo(java.math.BigDecimal.ZERO) <= 0
                    || threshold.compareTo(java.math.BigDecimal.ONE) > 0) {
                throw new com.chua.payment.support.exception.PaymentException("预支付剩余阈值必须在 0 到 1 之间");
            }
            entity.setPrepayRemainThreshold(threshold);
        }
        if (dto.withdrawMode() != null) {
            if (!com.chua.payment.support.enums.WithdrawMode.isValid(dto.withdrawMode())) {
                throw new com.chua.payment.support.exception.PaymentException("提现模式不合法，仅支持 CUSTOM / FULL / BOTH");
            }
            entity.setWithdrawMode(com.chua.payment.support.enums.WithdrawMode
                    .parse(dto.withdrawMode()).name());
        }
        if (dto.withdrawSingleLimit() != null) {
            if (dto.withdrawSingleLimit().signum() < 0) {
                throw new com.chua.payment.support.exception.PaymentException("全局单笔提现上限不能为负数");
            }
            entity.setWithdrawSingleLimit(dto.withdrawSingleLimit());
        }
        if (dto.withdrawDailyLimit() != null) {
            if (dto.withdrawDailyLimit().signum() < 0) {
                throw new com.chua.payment.support.exception.PaymentException("全局日累计提现上限不能为负数");
            }
            entity.setWithdrawDailyLimit(dto.withdrawDailyLimit());
        }
        if (dto.memberRepeatPurchase() != null) {
            entity.setMemberRepeatPurchase(dto.memberRepeatPurchase());
        }
        if (entity.getWithdrawMode() == null) {
            entity.setWithdrawMode(com.chua.payment.support.enums.WithdrawMode.BOTH.name());
        }
        if (entity.getMemberRepeatPurchase() == null) {
            entity.setMemberRepeatPurchase(false);
        }
        entity.setRemark(dto.remark());
        if (entity.getId() == null) {
            paymentGlobalConfigMapper.insert(entity);
        } else {
            paymentGlobalConfigMapper.updateById(entity);
        }
        return toVO(entity);
    }

    /**
     * 转换为视图对象
     *
     * @param entity 实体
     * @return 转换后的配置视图对象
     */
    private PaymentGlobalConfigVO toVO(PaymentGlobalConfig entity) {
        String baseUrl = normalize(entity.getPaymentNotifyBaseUrl());
        return new PaymentGlobalConfigVO(
                entity.getConfigKey(),
                entity.getPaymentNotifyBaseUrl(),
                entity.getPaymentReturnUrl(),
                entity.getPaymentCallbackPathTemplate(),
                entity.getPaymentAutoRefreshSeconds(),
                entity.getRemark(),
                baseUrl == null ? null : baseUrl + "/api/notify/wechat/pay/DEMO_ORDER/10001",
                baseUrl == null ? null : baseUrl + "/api/notify/wechat/refund/DEMO_REFUND/10001",
                entity.getCouponDeductWithdrawable(),
                entity.getPaymentAmountAlwaysVisible() != null && entity.getPaymentAmountAlwaysVisible(),
                toAlipaySettingsVO(entity),
                entity.getPrepayEnabled() != null && entity.getPrepayEnabled(),
                entity.getPrepayRemainThreshold() != null
                        ? entity.getPrepayRemainThreshold()
                        : new java.math.BigDecimal("0.2000"),
                com.chua.payment.support.enums.WithdrawMode.parse(entity.getWithdrawMode()).name(),
                entity.getWithdrawSingleLimit() != null
                        ? entity.getWithdrawSingleLimit()
                        : new java.math.BigDecimal("50.00"),
                entity.getWithdrawDailyLimit() != null
                        ? entity.getWithdrawDailyLimit()
                        : new java.math.BigDecimal("200.00"),
                entity.getMemberRepeatPurchase() != null && entity.getMemberRepeatPurchase(),
                entity.getUpdatedAt());
    }

    /**
     * 写入支付宝接入参数：{@code null} 表示不改动，字段 {@code null} 表示保持原值，
     * 应用私钥传空串表示清空、传非空表示覆盖（加密后落库）。
     *
     * @param entity 目标实体
     * @param dto    支付宝参数
     */
    private void applyAlipaySettings(PaymentGlobalConfig entity, AlipaySettingsDTO dto) {
        if (dto == null) {
            return;
        }
        if (dto.appId() != null) {
            entity.setAlipayAppId(dto.appId().trim());
        }
        if (dto.publicKey() != null) {
            entity.setAlipayPublicKey(dto.publicKey().trim());
        }
        if (dto.privateKey() != null) {
            entity.setAlipayPrivateKey(StringUtils.hasText(dto.privateKey())
                    ? paymentCipherService.encrypt(dto.privateKey().trim())
                    : "");
        }
        if (dto.sandbox() != null) {
            entity.setAlipaySandbox(dto.sandbox());
        }
        if (dto.serverUrl() != null) {
            entity.setAlipayServerUrl(dto.serverUrl().trim());
        }
        if (dto.signType() != null) {
            entity.setAlipaySignType(dto.signType().trim());
        }
        if (dto.charset() != null) {
            entity.setAlipayCharset(dto.charset().trim());
        }
        if (dto.format() != null) {
            entity.setAlipayFormat(dto.format().trim());
        }
        if (dto.connectTimeout() != null) {
            entity.setAlipayConnectTimeout(dto.connectTimeout());
        }
        if (dto.readTimeout() != null) {
            entity.setAlipayReadTimeout(dto.readTimeout());
        }
        if (dto.keepAliveDuration() != null) {
            entity.setAlipayKeepAliveDuration(dto.keepAliveDuration());
        }
    }

    /**
     * 组装支付宝接入参数视图（应用私钥只回传是否已配置）。
     *
     * @param entity 配置实体
     * @return 支付宝参数视图
     */
    private AlipaySettingsVO toAlipaySettingsVO(PaymentGlobalConfig entity) {
        return new AlipaySettingsVO(
                entity.getAlipayAppId(),
                StringUtils.hasText(entity.getAlipayPrivateKey()),
                entity.getAlipayPublicKey(),
                entity.getAlipaySandbox() != null && entity.getAlipaySandbox(),
                entity.getAlipayServerUrl(),
                entity.getAlipaySignType(),
                entity.getAlipayCharset(),
                entity.getAlipayFormat(),
                entity.getAlipayConnectTimeout(),
                entity.getAlipayReadTimeout(),
                entity.getAlipayKeepAliveDuration());
    }

    /**
     * 规范化地址：去掉末尾斜杠
     * @param value 值
     * @return 返回值
    */
    private String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
