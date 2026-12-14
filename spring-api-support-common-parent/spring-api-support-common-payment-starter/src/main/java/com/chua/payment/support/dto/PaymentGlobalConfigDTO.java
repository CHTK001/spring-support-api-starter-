package com.chua.payment.support.dto;

/**
 * 支付全局配置 DTO
 *
 * @param paymentNotifyBaseUrl         支付通知基础URL
 * @param paymentReturnUrl             支付返回值URL
 * @param paymentCallbackPathTemplate  支付回调路径模板
 * @param paymentAutoRefreshSeconds    支付自动刷新秒数
 * @param couponDeductWithdrawable     优惠券抵扣是否可提现
 * @param paymentAmountAlwaysVisible   金额是否始终明文展示：true-明文 false-脱敏
 * @param alipay                       支付宝接入参数（平台默认值，null 表示不改动）
 * @param withdrawMode                 提现模式：CUSTOM / FULL / BOTH（null 表示不改动）
 * @param withdrawSingleLimit          全局单笔提现上限（null 表示不改动，0 表示不限制）
 * @param withdrawDailyLimit           全局日累计提现上限（null 表示不改动，0 表示不限制）
 * @param memberRepeatPurchase         会员是否允许重复购买（null 表示不改动）
 * @param remark                       备注
 * @author CH
 * @since 4.0.0
 */
public record PaymentGlobalConfigDTO(
        String paymentNotifyBaseUrl,
        String paymentReturnUrl,
        String paymentCallbackPathTemplate,
        Integer paymentAutoRefreshSeconds,
        Boolean couponDeductWithdrawable,
        Boolean paymentAmountAlwaysVisible,
        AlipaySettingsDTO alipay,
        Boolean prepayEnabled,
        java.math.BigDecimal prepayRemainThreshold,
        String withdrawMode,
        java.math.BigDecimal withdrawSingleLimit,
        java.math.BigDecimal withdrawDailyLimit,
        Boolean memberRepeatPurchase,
        String remark) {
}
