package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单商品明细视图对象
 *
 * @param id             明细标识
 * @param productId      商品标识
 * @param productName    商品名称
 * @param unitPrice      单价
 * @param quantity       数量
 * @param unit           计量单位（来自商品扩展表，缺失为 null）
 * @param lineAmount     行金额
 * @param discountAmount 行优惠金额
 * @param source         来源
 * @param createdAt      创建时间
 * @since 2026-03-18
 * @author CH
 */
public record OrderItemVO(
        Long id,
        Long productId,
        String productName,
        BigDecimal unitPrice,
        Integer quantity,
        String unit,
        BigDecimal lineAmount,
        BigDecimal discountAmount,
        String source,
        LocalDateTime createdAt) implements Serializable {

    private static final long serialVersionUID = 1L; // 序列化版本uid
}
