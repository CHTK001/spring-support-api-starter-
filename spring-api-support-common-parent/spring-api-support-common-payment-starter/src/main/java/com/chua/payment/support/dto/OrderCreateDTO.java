package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 订单创建数据传输对象
 *
 * @param merchantId      商户ID
 * @param channelId       渠道标识
 * @param userId          用户标识
 * @param businessOrderNo 业务订单NO
 * @param channelType     渠道类型
 * @param channelSubType  渠道SUB类型
 * @param orderAmount     订单金额
 * @param discountAmount  优惠金额
 * @param currency        币种
 * @param subject         主题
 * @param body            请求体
 * @param notifyUrl       通知URL
 * @param returnUrl       返回值URL
 * @param expireMinutes   过期分钟数
 * @param remark          备注
 * @param couponNo        优惠券号（可选，传入则下单时核销抵扣）
 * @param productId       商品ID（可选，会员折扣适用范围为指定商品时用于命中判定）
 * @param items           商品明细行（可选，多商品时逐行命中会员折扣并落明细快照；空则走单商品口径）
 * @since 2026-03-18
 * @author CH
 */
public record OrderCreateDTO(
        Long merchantId,
        Long channelId,
        Long userId,
        String businessOrderNo,
        String channelType,
        String channelSubType,
        BigDecimal orderAmount,
        BigDecimal discountAmount,
        String currency,
        String subject,
        String body,
        String notifyUrl,
        String returnUrl,
        Integer expireMinutes,
        String remark,
        String couponNo,
        Long productId,
        List<OrderItemCreateDTO> items) implements Serializable {

    /** 兼容构造：不带商品ID（会员折扣按商户/渠道口径命中） */
    public OrderCreateDTO(Long merchantId, Long channelId, Long userId, String businessOrderNo,
                          String channelType, String channelSubType, BigDecimal orderAmount,
                          BigDecimal discountAmount, String currency, String subject, String body,
                          String notifyUrl, String returnUrl, Integer expireMinutes, String remark,
                          String couponNo) {
        this(merchantId, channelId, userId, businessOrderNo, channelType, channelSubType, orderAmount,
                discountAmount, currency, subject, body, notifyUrl, returnUrl, expireMinutes, remark,
                couponNo, null, null);
    }

    /** 兼容构造：带单商品ID、明细为空（会员折扣按单商品口径命中） */
    public OrderCreateDTO(Long merchantId, Long channelId, Long userId, String businessOrderNo,
                          String channelType, String channelSubType, BigDecimal orderAmount,
                          BigDecimal discountAmount, String currency, String subject, String body,
                          String notifyUrl, String returnUrl, Integer expireMinutes, String remark,
                          String couponNo, Long productId) {
        this(merchantId, channelId, userId, businessOrderNo, channelType, channelSubType, orderAmount,
                discountAmount, currency, subject, body, notifyUrl, returnUrl, expireMinutes, remark,
                couponNo, productId, null);
    }

    private static final long serialVersionUID = 1L; // 序列化版本uid
}
