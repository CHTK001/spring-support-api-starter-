package com.chua.payment.support.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.spi.result.PaymentResult;
import com.chua.payment.support.dto.ConsumeRequest;
import com.chua.payment.support.dto.OrderCreateDTO;
import com.chua.payment.support.dto.PrepayRequest;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.service.PaymentOrderService;
import com.chua.payment.support.service.PaymentPrepayService;
import com.chua.payment.support.vo.PrepayResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统一预支付接口：所有支付方式共用「预付 → 消费 → 剩余退还 → 结算」链路。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Tag(name = "统一预支付", description = "预存资金、按实消费、剩余退还与结算")
@RestController
@RequestMapping("/prepay")
@RequiredArgsConstructor
@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
public class PrepayController {

    /**
     * 统一预支付服务
     */
    private final PaymentPrepayService paymentPrepayService;
    /**
     * 支付订单服务（创建真实预付款订单）
     */
    private final PaymentOrderService paymentOrderService;
    /**
     * 支付订单映射器
     */
    private final PaymentOrderMapper paymentOrderMapper;

    /**
     * 预存资金（钱包等内部台账直接入金）。
     *
     * @param request 预支付请求
     * @return 预支付结果
     */
    @Operation(summary = "预存资金")
    @PostMapping("/prepay")
    public ReturnResult<PrepayResult> prepay(@RequestBody PrepayRequest request) {
        return ReturnResult.ok(paymentPrepayService.prepay(request));
    }

    /**
     * 创建第三方真实预付款订单（当前支持支付宝），返回渠道签名表单，由用户完成付款；
     * 回调成功后自动入金到目标订单的钱包余额。
     *
     * @param request 目标订单号与预付金额
     * @return 渠道支付结果（含 formHtml）
     */
    @Operation(summary = "创建第三方预付款订单")
    @PostMapping("/order")
    public ReturnResult<PaymentResult> createPrepayOrder(@RequestBody PrepayRequest request) {
        PaymentOrder target = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderNo, request.orderNo())
                .last("limit 1"));
        if (target == null) {
            throw new com.chua.payment.support.exception.PaymentException("目标支付订单不存在：" + request.orderNo());
        }
        OrderCreateDTO dto = new OrderCreateDTO(
                target.getMerchantId(), target.getChannelId(), target.getUserId(),
                "PREPAY-" + System.currentTimeMillis(),
                target.getChannelType(), target.getChannelSubType(),
                request.prepayAmount(), java.math.BigDecimal.ZERO, target.getCurrency(),
                "预付款-" + target.getSubject(), "预付款：回调成功后按实消费、剩余退还",
                null, null, 30,
                "PREPAY_TARGET:" + target.getOrderNo(), null);
        PaymentOrder created = paymentOrderMapper.selectById(paymentOrderService.createOrder(dto).id());
        return ReturnResult.ok(paymentOrderService.payOrder(created.getId(), null));
    }

    /**
     * 按实际费用消费，剩余低于阈值时结束并退还。
     *
     * @param request 消费请求
     * @return 结算结果
     */
    @Operation(summary = "按实消费并结算")
    @PostMapping("/consume")
    public ReturnResult<PrepayResult> consume(@RequestBody ConsumeRequest request) {
        return ReturnResult.ok(paymentPrepayService.consume(request));
    }

    /**
     * 查询预支付状态。
     *
     * @param orderNo 订单号
     * @return 预支付结果
     */
    @Operation(summary = "查询预支付状态")
    @GetMapping("/status")
    public ReturnResult<PrepayResult> status(@RequestParam String orderNo) {
        return ReturnResult.ok(paymentPrepayService.status(orderNo));
    }
}
