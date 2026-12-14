package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员开通订单视图对象
 *
 * @param id                主键ID
 * @param orderNo           开通订单号
 * @param planId            套餐ID
 * @param planName          套餐名称快照
 * @param merchantId        商户ID
 * @param userId            用户ID
 * @param billingCycle      计费周期：MONTH / YEAR
 * @param amount            应付金额
 * @param paidAmount        实付金额
 * @param currency          币种
 * @param status            状态：PENDING / PAID / CANCELLED / FAILED
 * @param payChannelType    支付渠道类型
 * @param payOrderNo        关联支付订单号
 * @param thirdPartyNo      第三方支付单号
 * @param effectStartAt     本次生效开始快照
 * @param effectExpireAt    本次到期时刻快照
 * @param remark            备注
 * @param createdAt         创建时间
 * @param updatedAt         更新时间
 * @author CH
 * @since 4.0.0
 */
public record MemberOrderVO(
        Long id,
        String orderNo,
        Long planId,
        String planName,
        Long merchantId,
        Long userId,
        String billingCycle,
        BigDecimal amount,
        BigDecimal paidAmount,
        String currency,
        String status,
        String payChannelType,
        String payOrderNo,
        String thirdPartyNo,
        LocalDateTime effectStartAt,
        LocalDateTime effectExpireAt,
        String remark,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
