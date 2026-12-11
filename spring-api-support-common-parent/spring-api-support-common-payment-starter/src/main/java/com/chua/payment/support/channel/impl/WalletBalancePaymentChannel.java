package com.chua.payment.support.channel.impl;

import com.chua.payment.support.channel.PaymentChannel;
import com.chua.payment.support.channel.PaymentRequest;
import com.chua.payment.support.channel.PaymentResult;
import com.chua.payment.support.channel.RefundRequest;
import com.chua.payment.support.channel.RefundResult;
import com.chua.payment.support.channel.support.AbstractMerchantPaymentChannel;
import com.chua.payment.support.configuration.PaymentQrCodeProperties;
import com.chua.payment.support.configuration.WalletQrToken;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.vo.QrCodeResult;
import com.chua.payment.support.dto.WalletRefundRequest;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.service.MerchantChannelService;
import com.chua.payment.support.service.WalletAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * 钱包余额支付
 * @author CH
 * @since 4.0.0
 */
@Component
public class WalletBalancePaymentChannel extends AbstractMerchantPaymentChannel implements PaymentChannel {

    /**
     * wallet 账户服务
     */
    private final WalletAccountService walletAccountService;

    /**
     * 钱包一次性扫码令牌
     */
    private final WalletQrToken walletQrToken;

    /**
     * 二维码配置
     */
    private final PaymentQrCodeProperties qrCodeProperties;

    /**
     * 创建钱包余额支付通道实例
     * @param merchantChannelService merchant 通道服务
     * @param objectMapper 对象映射器
     * @param walletAccountService wallet 账户服务
     * @param walletQrToken 钱包一次性扫码令牌
     * @param qrCodeProperties 二维码配置
     */
    public WalletBalancePaymentChannel(MerchantChannelService merchantChannelService,
                                       ObjectMapper objectMapper,
                                       WalletAccountService walletAccountService,
                                       WalletQrToken walletQrToken,
                                       PaymentQrCodeProperties qrCodeProperties) {
        super(merchantChannelService, objectMapper);
        this.walletAccountService = walletAccountService;
        this.walletQrToken = walletQrToken;
        this.qrCodeProperties = qrCodeProperties;
    }

    @Override
    /**
     * 是否支持该通道
     * @param channelSubType 字符串
     * @param channelType 字符串
     * @return 返回值
    */
    public boolean supports(String channelType, String channelSubType) {
        return "WALLET".equalsIgnoreCase(channelType) && "BALANCE".equalsIgnoreCase(channelSubType);
    }

    @Override
    /**
     * 钱包扫码：生成指向确认接口的一次性签名令牌 URL，扫码后由确认接口真实扣余额。
     * @param channel 通道配置
     * @param request 请求参数
     * @return 二维码结果
     */
    public QrCodeResult qrcode(MerchantChannel channel, PaymentRequest request) {
        if (request.orderNo() == null) {
            throw new PaymentException("钱包扫码必须提供订单号");
        }
        long ttlMillis = qrCodeProperties.getTtlSeconds() * 1000L;
        String token = walletQrToken.create(request.orderNo(), ttlMillis);
        String baseUrl = qrCodeProperties.getBaseUrl();
        String codeUrl = (baseUrl != null && !baseUrl.isBlank() ? trimTrailingSlash(baseUrl) : "")
                + "/api/qrcode/wallet/confirm?token=" + token;
        return new QrCodeResult(request.orderNo(), codeUrl, "WALLET", System.currentTimeMillis() + ttlMillis);
    }

    private String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    @Override
    /**
     * 发起支付
     * @param channel 参数
     * @param request 参数
     * @return 返回值
     */
    public PaymentResult pay(MerchantChannel channel, PaymentRequest request) {
        if (request.userId() == null) {
            throw new PaymentException("钱包支付必须提供 userId");
        }
        walletAccountService.pay(new WalletPayRequest(
                channel.getMerchantId(),
                request.userId(),
                request.amount(),
                request.orderNo(),
                "wallet-pay",
                firstNonBlank(request.subject(), request.body(), request.orderNo())));

        PaymentResult result = new PaymentResult(true, "WALLET_PAY_" + request.orderNo(), "钱包余额支付成功", null,
                null, null, null, null, request.amount(), "PAID", "wallet-balance-pay");
        return result;
    }

    @Override
    /**
     * 查询支付结果
     * @param channel 参数
     * @param orderNo 字符串
     * @return 返回值
    */
    public PaymentResult query(MerchantChannel channel, String orderNo) {
        WalletAccountLog log = walletAccountService.getLog("PAY", channel.getMerchantId(), null, orderNo);
        PaymentResult result = new PaymentResult(log != null,
                log != null ? "WALLET_PAY_" + orderNo : null,
                log != null ? "钱包余额支付成功" : "未找到钱包支付记录",
                null, null, null, null, null,
                log != null ? log.getChangeAmount() : null,
                log != null ? "PAID" : "FAILED",
                log != null ? toJson(log) : null);
        return result;
    }

    @Override
    /**
     * 申请退款
     * @param channel 参数
     * @param request 参数
     * @return 返回值
    */
    public RefundResult refund(MerchantChannel channel, RefundRequest request) {
        if (request.userId() == null) {
            throw new PaymentException("钱包退款缺少用户上下文");
        }
        walletAccountService.refund(new WalletRefundRequest(
                channel.getMerchantId(),
                request.userId(),
                request.refundAmount(),
                request.refundNo(),
                "wallet-refund",
                request.reason()));

        RefundResult result = new RefundResult(true, request.refundNo(), "WALLET_REFUND_" + request.refundNo(),
                "钱包退款成功", request.refundAmount(), "REFUNDED", "wallet-balance-refund");
        return result;
    }

    @Override
    /**
     * 查询退款结果
     * @param channel 参数
     * @param request 参数
     * @return 返回值
    */
    public RefundResult queryRefund(MerchantChannel channel, RefundRequest request) {
        WalletAccountLog log = walletAccountService.getLog("REFUND", channel.getMerchantId(), null, request.refundNo());
        RefundResult result = new RefundResult(log != null, request.refundNo(),
                log != null ? "WALLET_REFUND_" + request.refundNo() : null,
                log != null ? "钱包退款成功" : "未找到钱包退款记录",
                log != null ? log.getChangeAmount() : request.refundAmount(),
                log != null ? "REFUNDED" : "FAILED",
                log != null ? toJson(log) : null);
        return result;
    }

}
