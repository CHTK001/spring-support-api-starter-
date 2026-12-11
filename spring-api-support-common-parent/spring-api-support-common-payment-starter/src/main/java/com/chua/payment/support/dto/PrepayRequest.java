package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 统一预支付请求：先按预付金额充值到钱包余额，后续按实际消费扣减。
 *
 * @param orderNo     订单号
 * @param prepayAmount 预付金额
 * @param operator    操作人
 * @author CH
 * @since 4.0.0.51
 */
public record PrepayRequest(String orderNo, BigDecimal prepayAmount, String operator) implements Serializable {
}
