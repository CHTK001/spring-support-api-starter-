package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 会员折扣多行试算请求：与普通下单多商品明细同口径，逐行按商品ID命中适用范围。
 *
 * @param merchantId  商户ID
 * @param userId      用户ID
 * @param channelType 渠道类型（可空，不限渠道）
 * @param items       明细行（商品ID可空，金额为该行原价）
 * @author CH
 * @since 4.0.0
 */
public record MemberDiscountLinesPreviewDTO(
        Long merchantId,
        Long userId,
        String channelType,
        List<Item> items
) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 试算明细行。
     *
     * @param productId 商品ID（指定商品范围时用于命中判定）
     * @param amount    该行原价
     */
    public record Item(Long productId, BigDecimal amount) implements Serializable {
        private static final long serialVersionUID = 1L;
    }
}
