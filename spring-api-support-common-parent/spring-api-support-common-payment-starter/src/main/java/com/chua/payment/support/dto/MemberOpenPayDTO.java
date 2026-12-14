package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 会员开通支付收口数据传输对象
 *
 * @param paidAmount    实付金额（元，null 按应付金额）
 * @param payOrderNo    关联支付订单号
 * @param thirdPartyNo  第三方支付单号
 * @param payChannelType 支付渠道类型
 * @author CH
 * @since 4.0.0
 */
public record MemberOpenPayDTO(
        BigDecimal paidAmount,
        String payOrderNo,
        String thirdPartyNo,
        String payChannelType
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
