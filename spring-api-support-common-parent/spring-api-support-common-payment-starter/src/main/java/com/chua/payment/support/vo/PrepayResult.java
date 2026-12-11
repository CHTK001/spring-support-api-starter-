package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 统一预支付结果。
 *
 * @param orderNo        订单号
 * @param prepayAmount   预付金额
 * @param consumedAmount 已消费金额
 * @param remainingAmount 剩余可用金额
 * @param refundedAmount 本次退还金额
 * @param settled        是否已结束服务并结算
 * @param status         订单状态
 * @author CH
 * @since 4.0.0.51
 */
public record PrepayResult(
        String orderNo,
        BigDecimal prepayAmount,
        BigDecimal consumedAmount,
        BigDecimal remainingAmount,
        BigDecimal refundedAmount,
        boolean settled,
        String status) implements Serializable {
}
