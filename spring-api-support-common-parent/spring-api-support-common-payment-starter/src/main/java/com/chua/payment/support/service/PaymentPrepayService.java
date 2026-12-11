package com.chua.payment.support.service;

import com.chua.payment.support.dto.ConsumeRequest;
import com.chua.payment.support.dto.PrepayRequest;
import com.chua.payment.support.vo.PrepayResult;

/**
 * 统一预支付门户：所有支付方式共用「预付 → 消费 → 剩余退还 → 回调结算」链路。
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface PaymentPrepayService {

    /**
     * 预存资金到钱包余额（所有支付方式共用同一台账）。
     *
     * @param request 预支付请求
     * @return 预支付结果
     */
    PrepayResult prepay(PrepayRequest request);

    /**
     * 按实际发生费用消费，并在剩余低于阈值时结束服务、退还剩余。
     *
     * @param request 消费请求
     * @return 结算结果
     */
    PrepayResult consume(ConsumeRequest request);

    /**
     * 预付款订单回调成功后，把实收金额入金到目标订单的钱包余额（幂等）。
     *
     * @param prepayOrderNo 预付款订单号
     * @return 预支付结果
     */
    PrepayResult creditPrepay(String prepayOrderNo);

    /**
     * 查询预支付状态。
     *
     * @param orderNo 订单号
     * @return 预支付结果
     */
    PrepayResult status(String orderNo);
}
