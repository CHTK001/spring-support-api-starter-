package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.channel.PaymentChannel;
import com.chua.payment.support.channel.PaymentChannelRegistry;
import com.chua.payment.support.channel.PaymentRequest;
import com.chua.payment.support.configuration.WalletQrToken;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.enums.OrderState;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.lock.PaymentIdempotentSupport;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.service.PaymentOrderService;
import com.chua.payment.support.service.PaymentQrCodeService;
import com.chua.payment.support.service.WalletAccountService;
import com.chua.payment.support.vo.QrCodeResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 待支付订单二维码服务实现。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Service
@RequiredArgsConstructor
public class PaymentQrCodeServiceImpl implements PaymentQrCodeService {

    private static final String IDEMPOTENT_SCENE = "payment:qrcode:wallet";

    private final PaymentOrderMapper paymentOrderMapper;
    private final MerchantChannelMapper merchantChannelMapper;
    private final PaymentChannelRegistry paymentChannelRegistry;
    private final PaymentOrderService paymentOrderService;
    private final WalletAccountService walletAccountService;
    private final WalletQrToken walletQrToken;
    private final PaymentIdempotentSupport paymentIdempotentSupport;

    @Override
    public QrCodeResult generate(String orderNo) {
        PaymentOrder order = requireOrder(orderNo);
        String status = order.getStatus();
        if (!OrderState.PENDING.name().equalsIgnoreCase(status)
                && !OrderState.PAYING.name().equalsIgnoreCase(status)) {
            throw new PaymentException("订单不是待支付状态，无法生成二维码: " + status);
        }
        MerchantChannel channel = merchantChannelMapper.selectById(order.getChannelId());
        if (channel == null) {
            throw new PaymentException("订单支付方式不存在: " + order.getChannelId());
        }
        PaymentChannel paymentChannel = paymentChannelRegistry.getChannel(order.getChannelType(), order.getChannelSubType());
        PaymentRequest request = new PaymentRequest(
                order.getOrderNo(), order.getUserId(), order.getOrderAmount(),
                order.getSubject(), order.getBody(), order.getNotifyUrl(), order.getReturnUrl(),
                order.getCurrency(), order.getExpireTime(), null, null, null, null,
                order.getBusinessOrderNo());
        return paymentChannel.qrcode(channel, request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirmWallet(String token) {
        WalletQrToken.Payload payload = walletQrToken.verify(token);
        String orderNo = payload.orderNo();
        PaymentOrder order = requireOrder(orderNo);
        if (!OrderState.PENDING.name().equalsIgnoreCase(order.getStatus())
                && !OrderState.PAYING.name().equalsIgnoreCase(order.getStatus())) {
            throw new PaymentException("订单不是待支付状态，无法确认付款: " + order.getStatus());
        }
        String result = paymentIdempotentSupport.execute(IDEMPOTENT_SCENE, orderNo, () -> {
            if (order.getUserId() == null) {
                throw new PaymentException("钱包扫码订单缺少用户上下文: " + orderNo);
            }
            walletAccountService.pay(new WalletPayRequest(
                    order.getMerchantId(), order.getUserId(), order.getOrderAmount(),
                    orderNo, "qrcode-wallet", "扫码支付-" + order.getSubject()));
            paymentOrderService.paySuccess(
                    order.getId(), order.getOrderAmount(), "WALLET_QR_" + orderNo, "qrcode-wallet");
            return orderNo;
        });
        return result != null ? result : orderNo;
    }

    @Override
    public byte[] renderPng(String codeUrl) {
        if (!org.springframework.util.StringUtils.hasText(codeUrl)) {
            throw new PaymentException("二维码内容不能为空");
        }
        try {
            com.chua.common.support.lang.qr.QrSetting setting = new com.chua.common.support.lang.qr.QrSetting();
            setting.setWidth(320);
            setting.setHeight(320);
            setting.setCodeLevel(com.chua.common.support.lang.qr.CodeLevel.M);
            com.chua.common.support.lang.qr.CodePointSetting point = new com.chua.common.support.lang.qr.CodePointSetting();
            point.setCodePoint(com.chua.common.support.lang.qr.CodePointStyle.RECTANGLE);
            point.setCodePointColor("#102030");
            setting.setCodePointSetting(point);
            com.chua.common.support.lang.qr.CodeEyeSetting eye = new com.chua.common.support.lang.qr.CodeEyeSetting();
            eye.setCodeEye(com.chua.common.support.lang.qr.CodeEyeStyle.CIRCLE);
            eye.setCodeEyeColor("#102030");
            setting.setCodeEyeSetting(eye);
            com.chua.common.support.lang.qr.AbstractQrCode qrCode = com.chua.common.support.spi.ServiceProvider
                    .of(com.chua.common.support.lang.qr.AbstractQrCode.class)
                    .getNewExtension("zxing", setting);
            if (qrCode == null) {
                throw new PaymentException("未安装二维码渲染实现（utils-support-zxing-starter）");
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            qrCode.out(codeUrl, out);
            return out.toByteArray();
        } catch (PaymentException e) {
            throw e;
        } catch (Exception e) {
            throw new PaymentException("二维码生成失败", e);
        }
    }

    private PaymentOrder requireOrder(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            throw new PaymentException("订单号不能为空");
        }
        PaymentOrder order = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderNo, orderNo)
                .eq(PaymentOrder::getDeleted, 0)
                .last("limit 1"));
        if (order == null) {
            throw new PaymentException("支付订单不存在: " + orderNo);
        }
        return order;
    }
}
