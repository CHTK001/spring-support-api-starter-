package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单创建商品明细行（可选）：用于会员折扣按行命中指定商品范围，并落 {@code pay_order_item} 快照。
 *
 * @param productId   商品ID
 * @param productNo   商品编码（快照，可空）
 * @param productName 商品名称（快照，可空）
 * @param unitPrice   单价（元，必填大于0）
 * @param quantity    数量（必填大于0，缺省按 1）
 * @param source      来源（可空，缺省 {@code MEMBER_DISCOUNT} 行标记时由服务回落 CREATE）
 * @author CH
 * @since 4.0.0
 */
public record OrderItemCreateDTO(
        Long productId,
        String productNo,
        String productName,
        BigDecimal unitPrice,
        Integer quantity,
        String source
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
