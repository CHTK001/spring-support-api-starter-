package com.chua.payment.support.controller;

import com.chua.payment.support.dto.ConsumeRequest;
import com.chua.payment.support.dto.PrepayRequest;
import com.chua.payment.support.service.PaymentPrepayService;
import com.chua.payment.support.vo.PrepayResult;
import com.chua.common.support.lang.code.ReturnResult;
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
public class PrepayController {

    /**
     * 统一预支付服务
     */
    private final PaymentPrepayService paymentPrepayService;

    /**
     * 预存资金。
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
