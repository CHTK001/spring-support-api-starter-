package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 会员折扣预览视图对象（下单前只读试算：原价、折后价、优惠额与命中套餐）
 *
 * @param memberActive   会员当前是否有效
 * @param planId         命中套餐ID（无命中为 null）
 * @param planName       命中套餐名称（无命中为 null）
 * @param discountRate   命中折扣率（无命中回 1）
 * @param originalAmount 原价
 * @param payableAmount  折后应付
 * @param discountAmount 优惠金额（原价减折后）
 * @author CH
 * @since 4.0.0
 */
public record MemberDiscountPreviewVO(
        Boolean memberActive,
        Long planId,
        String planName,
        BigDecimal discountRate,
        BigDecimal originalAmount,
        BigDecimal payableAmount,
        BigDecimal discountAmount
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
