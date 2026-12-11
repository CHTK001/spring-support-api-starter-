package com.chua.payment.support.vo;

import java.io.Serializable;

/**
 * 待支付订单二维码结果。
 *
 * @param orderNo  订单号
 * @param codeUrl  扫码内容（支付宝原生 code_url 或钱包确认 URL）
 * @param channel  渠道类型
 * @param expireAt 过期时间（毫秒时间戳）
 * @author CH
 * @since 4.0.0.51
 */
public record QrCodeResult(String orderNo, String codeUrl, String channel, long expireAt) implements Serializable {
}
