package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单商品明细实体类
 *
 * @since 2026-03-18
 * @author CH
 */
@Data
@TableName("pay_order_item")
public class OrderItem {

    @TableId(value = "pay_order_item_id", type = IdType.AUTO)
    /**
     * 明细标识
     */
    private Long id;

    @TableField("pay_order_item_order_id")
    /**
     * 订单标识
     */
    private Long orderId;

    @TableField("pay_order_item_order_no")
    /**
     * 订单号
     */
    private String orderNo;

    @TableField("pay_order_item_product_id")
    /**
     * 商品标识
     */
    private Long productId;

    @TableField("pay_order_item_product_no")
    /**
     * 商品编码
     */
    private String productNo;

    @TableField("pay_order_item_product_name")
    /**
     * 商品名称
     */
    private String productName;

    @TableField("pay_order_item_unit_price")
    /**
     * 单价
     */
    private BigDecimal unitPrice;

    @TableField("pay_order_item_quantity")
    /**
     * 数量
     */
    private Integer quantity;

    @TableField("pay_order_item_line_amount")
    /**
     * 行金额
     */
    private BigDecimal lineAmount;

    @TableField("pay_order_item_discount_amount")
    /**
     * 行优惠金额
     */
    private BigDecimal discountAmount;

    @TableField("pay_order_item_source")
    /**
     * 来源
     */
    private String source;

    @TableField(value = "pay_order_item_created_at", fill = FieldFill.INSERT)
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
