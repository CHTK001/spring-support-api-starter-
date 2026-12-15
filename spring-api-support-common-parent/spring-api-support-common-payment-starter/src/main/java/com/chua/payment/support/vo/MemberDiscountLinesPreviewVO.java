package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 会员折扣多行试算结果：汇总与逐行命中明细（顺序与请求行一致）。
 *
 * @param memberActive   会员当前是否有效
 * @param planId         命中套餐ID（无命中为 null）
 * @param planName       命中套餐名称（无命中为 null）
 * @param discountRate   命中折扣率（无命中回 1）
 * @param originalAmount 各行原价合计
 * @param payableAmount  折后应付合计
 * @param discountAmount 汇总优惠（原价减折后）
 * @param lines          逐行结果（与请求行同序，未命中行优惠为 0）
 * @author CH
 * @since 4.0.0
 */
public record MemberDiscountLinesPreviewVO(
        Boolean memberActive,
        Long planId,
        String planName,
        BigDecimal discountRate,
        BigDecimal originalAmount,
        BigDecimal payableAmount,
        BigDecimal discountAmount,
        List<Line> lines
) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 逐行试算结果。
     *
     * @param productId      商品ID
     * @param originalAmount 该行原价
     * @param payableAmount  该行折后应付（未命中为原价）
     * @param discountAmount 该行优惠（未命中为 0）
     * @param matched        是否命中折扣范围
     */
    public record Line(Long productId, BigDecimal originalAmount, BigDecimal payableAmount,
                       BigDecimal discountAmount, Boolean matched) implements Serializable {
        private static final long serialVersionUID = 1L;
    }
}
