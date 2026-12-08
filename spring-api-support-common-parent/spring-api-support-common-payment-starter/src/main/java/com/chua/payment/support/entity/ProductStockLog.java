package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品出入库记录。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Data
@TableName("pay_product_stock_log")
public class ProductStockLog {

    @TableId(value = "pay_product_stock_log_id", type = IdType.AUTO)
    private Long id;

    @TableField("pay_product_stock_log_product_id")
    private Long productId;

    @TableField("pay_product_stock_log_change_type")
    private String changeType;

    @TableField("pay_product_stock_log_delta")
    private BigDecimal delta;

    @TableField("pay_product_stock_log_before")
    private BigDecimal beforeQuantity;

    @TableField("pay_product_stock_log_after")
    private BigDecimal afterQuantity;

    @TableField("pay_product_stock_log_reason")
    private String reason;

    @TableField("pay_product_stock_log_operator")
    private String operator;

    @TableField("pay_product_stock_log_created_at")
    private LocalDateTime createdAt;
}
