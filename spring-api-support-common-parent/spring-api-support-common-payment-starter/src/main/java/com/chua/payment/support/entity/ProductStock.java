package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品库存：与商品一对一，承载实时数量与安全库存。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Data
@TableName("pay_product_stock")
public class ProductStock {

    @TableId(value = "pay_product_stock_id", type = IdType.AUTO)
    private Long id;

    @TableField("pay_product_stock_product_id")
    private Long productId;

    @TableField("pay_product_stock_quantity")
    private BigDecimal quantity;

    @TableField("pay_product_stock_safety_stock")
    private BigDecimal safetyStock;

    @TableField("pay_product_stock_version")
    private Integer version;

    @TableField(value = "pay_product_stock_created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "pay_product_stock_updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
