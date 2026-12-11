package com.chua.payment.support.service;

import com.chua.payment.support.vo.QrCodeResult;

/**
 * 待支付订单二维码服务：统一「订单 → 扫码内容」的生成与钱包扫码确认。
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface PaymentQrCodeService {

    /**
     * 为待支付订单生成扫码内容。
     *
     * @param orderNo 订单号
     * @return 二维码结果
     */
    QrCodeResult generate(String orderNo);

    /**
     * 钱包扫码确认：校验一次性令牌并对订单真实扣余额、标记支付成功。
     *
     * @param token 一次性扫码令牌
     * @return 确认后的订单号
     */
    String confirmWallet(String token);

    /**
     * 将扫码内容渲染为二维码 PNG 图片。
     *
     * @param codeUrl 扫码内容
     * @return PNG 字节
     */
    byte[] renderPng(String codeUrl);
}
