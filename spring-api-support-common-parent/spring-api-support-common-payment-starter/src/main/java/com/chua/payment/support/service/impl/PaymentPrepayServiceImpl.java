package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.dto.ConsumeRequest;
import com.chua.payment.support.dto.PrepayRequest;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.dto.WalletRechargeDTO;
import com.chua.payment.support.entity.PaymentGlobalConfig;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.service.PaymentGlobalConfigService;
import com.chua.payment.support.service.PaymentPrepayService;
import com.chua.payment.support.service.WalletAccountService;
import com.chua.payment.support.vo.PrepayResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 统一预支付实现：所有支付方式共用钱包余额台账与「预付 → 消费 → 剩余退还 → 结算」链路。
 *
 * <p>预付时按预付金额充值到钱包余额；每次消费只扣实际费用；当剩余金额低于
 * 全局配置的阈值（默认 20%）时结束服务并退还剩余，订单按已消费金额结算为 PAID。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Service
@RequiredArgsConstructor
public class PaymentPrepayServiceImpl implements PaymentPrepayService {

    /**
     * 支付订单映射器
     */
    private final PaymentOrderMapper paymentOrderMapper;
    /**
     * 钱包账户服务（统一资金台账）
     */
    private final WalletAccountService walletAccountService;
    /**
     * 支付全局配置（预支付开关与剩余阈值）
     */
    private final PaymentGlobalConfigService paymentGlobalConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrepayResult prepay(PrepayRequest request) {
        PaymentOrder order = requireOrder(request.orderNo());
        BigDecimal amount = requirePositive(request.prepayAmount(), "预付金额必须大于 0");
        if (!"PENDING".equals(order.getStatus())) {
            throw new PaymentException("仅待支付订单可以预存资金，当前状态：" + order.getStatus());
        }
        String rechargeNo = "PREPAY-" + order.getOrderNo() + "-" + UUID.randomUUID().toString().substring(0, 8);
        walletAccountService.recharge(new WalletRechargeDTO(
                order.getMerchantId(), order.getUserId(), rechargeNo, null, amount,
                defaultOperator(request.operator()), "统一预支付-预存"));
        order.setPrepayAmount(amount);
        order.setConsumedAmount(BigDecimal.ZERO);
        order.setThirdPartyOrderNo(rechargeNo);
        order.setStatus("PAYING");
        paymentOrderMapper.updateById(order);
        return result(order, BigDecimal.ZERO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrepayResult consume(ConsumeRequest request) {
        PaymentOrder order = requireOrder(request.orderNo());
        BigDecimal amount = requirePositive(request.amount(), "消费金额必须大于 0");
        BigDecimal prepaid = order.getPrepayAmount() == null ? BigDecimal.ZERO : order.getPrepayAmount();
        if (prepaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("订单未预存资金，不能消费");
        }
        BigDecimal consumed = order.getConsumedAmount() == null ? BigDecimal.ZERO : order.getConsumedAmount();
        BigDecimal remaining = prepaid.subtract(consumed);
        if (amount.compareTo(remaining) > 0) {
            throw new PaymentException("预付余额不足：剩余 " + remaining.setScale(2, BigDecimal.ROUND_HALF_UP) + " 元");
        }

        String operator = defaultOperator(request.operator());
        // 钱包按业务单号幂等：多次消费必须用不同流水号，否则后续消费被当作重复请求跳过，少扣余额
        String consumeNo = order.getOrderNo() + "-CONSUME-" + (consumed.intValue() + 1);
        walletAccountService.pay(new WalletPayRequest(
                order.getMerchantId(), order.getUserId(), amount, consumeNo,
                operator, request.reason() == null ? "统一预支付-消费" : request.reason()));
        consumed = consumed.add(amount);
        order.setConsumedAmount(consumed);
        order.setPaidAmount(consumed);

        BigDecimal remainingAfter = prepaid.subtract(consumed);
        BigDecimal threshold = threshold();
        boolean settled = remainingAfter.compareTo(prepaid.multiply(threshold)) <= 0;
        if (settled && remainingAfter.compareTo(BigDecimal.ZERO) > 0) {
            // 预支付剩余是从钱包余额扣回原支付渠道，不是再次入金；普通退款是入金，方向相反
            walletAccountService.pay(new WalletPayRequest(
                    order.getMerchantId(), order.getUserId(), remainingAfter,
                    "PREPAY-REFUND-" + order.getOrderNo(), operator, "统一预支付-退还剩余至原渠道"));
            order.setRefundAmount((order.getRefundAmount() == null ? BigDecimal.ZERO : order.getRefundAmount())
                    .add(remainingAfter));
            order.setStatus("PAID");
            order.setPayTime(LocalDateTime.now());
        }
        paymentOrderMapper.updateById(order);
        return result(order, settled ? remainingAfter : BigDecimal.ZERO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrepayResult creditPrepay(String prepayOrderNo) {
        PaymentOrder prepayOrder = requireOrder(prepayOrderNo);
        String targetNo = targetOrderNo(prepayOrder.getRemark());
        PaymentOrder target = requireOrder(targetNo);
        // 幂等：同一预付款订单只允许入金一次
        if (walletAccountService.getLog("RECHARGE", target.getMerchantId(), target.getUserId(), prepayOrderNo) != null) {
            return result(target, BigDecimal.ZERO);
        }
        BigDecimal amount = prepayOrder.getPaidAmount() == null ? BigDecimal.ZERO : prepayOrder.getPaidAmount();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("预付款订单没有实收金额，不能入金");
        }
        walletAccountService.recharge(new WalletRechargeDTO(
                target.getMerchantId(), target.getUserId(), prepayOrderNo, null, amount,
                "prepay-callback", "预付款回调入金"));
        target.setPrepayAmount(amount);
        target.setConsumedAmount(BigDecimal.ZERO);
        target.setThirdPartyOrderNo(prepayOrderNo);
        target.setStatus("PAYING");
        paymentOrderMapper.updateById(target);
        return result(target, BigDecimal.ZERO);
    }

    @Override
    public PrepayResult status(String orderNo) {
        return result(requireOrder(orderNo), BigDecimal.ZERO);
    }

    /**
     * 从预付款订单备注中解析目标订单号。
     *
     * @param remark 备注
     * @return 目标订单号
     */
    private String targetOrderNo(String remark) {
        if (remark == null || !remark.startsWith("PREPAY_TARGET:")) {
            throw new PaymentException("订单不是预付款订单：" + remark);
        }
        return remark.substring("PREPAY_TARGET:".length()).trim();
    }

    /**
     * 组装结果：剩余金额按当前已消费金额推导。
     *
     * @param order     订单
     * @param refunded  本次退还金额
     * @return 预支付结果
     */
    private PrepayResult result(PaymentOrder order, BigDecimal refunded) {
        BigDecimal prepaid = order.getPrepayAmount() == null ? BigDecimal.ZERO : order.getPrepayAmount();
        BigDecimal consumed = order.getConsumedAmount() == null ? BigDecimal.ZERO : order.getConsumedAmount();
        return new PrepayResult(
                order.getOrderNo(), prepaid, consumed, prepaid.subtract(consumed), refunded,
                "PAID".equals(order.getStatus()), order.getStatus());
    }

    /**
     * 读取剩余阈值，缺省 20%。
     *
     * @return 阈值
     */
    private BigDecimal threshold() {
        PaymentGlobalConfig config = paymentGlobalConfigService.getConfigEntity();
        if (config != null && config.getPrepayRemainThreshold() != null) {
            return config.getPrepayRemainThreshold();
        }
        return new BigDecimal("0.2000");
    }

    /**
     * 按订单号查询支付订单。
     *
     * @param orderNo 订单号
     * @return 订单
     */
    private PaymentOrder requireOrder(String orderNo) {
        PaymentOrder order = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderNo, orderNo)
                .last("limit 1"));
        if (order == null) {
            throw new PaymentException("支付订单不存在：" + orderNo);
        }
        return order;
    }

    /**
     * 校验正数金额。
     *
     * @param amount 金额
     * @param message 错误消息
     * @return 金额
     */
    private BigDecimal requirePositive(BigDecimal amount, String message) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(message);
        }
        return amount;
    }

    /**
     * 缺省操作人。
     *
     * @param operator 操作人
     * @return 操作人
     */
    private String defaultOperator(String operator) {
        return operator == null || operator.isBlank() ? "prepay-flow" : operator;
    }
}
