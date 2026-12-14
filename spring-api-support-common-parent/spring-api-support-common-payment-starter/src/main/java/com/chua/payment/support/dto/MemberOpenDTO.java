package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 会员开通下单数据传输对象
 *
 * @param merchantId     商户ID
 * @param userId         用户ID
 * @param planId         套餐ID
 * @param billingCycle   计费周期：MONTH / YEAR
 * @param payChannelType 支付渠道类型（钱包/微信/支付宝等，仅记录展示）
 * @param remark         备注
 * @author CH
 * @since 4.0.0
 */
public record MemberOpenDTO(
        Long merchantId,
        Long userId,
        Long planId,
        String billingCycle,
        String payChannelType,
        String remark
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
