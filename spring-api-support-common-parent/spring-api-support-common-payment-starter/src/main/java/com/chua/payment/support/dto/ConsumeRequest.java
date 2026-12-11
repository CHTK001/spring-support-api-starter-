package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 统一预支付消费请求。
 *
 * @param orderNo 订单号
 * @param amount  本次实际消费金额
 * @param reason  消费说明
 * @param operator 操作人
 * @author CH
 * @since 4.0.0.51
 */
public record ConsumeRequest(String orderNo, BigDecimal amount, String reason, String operator) implements Serializable {
}
