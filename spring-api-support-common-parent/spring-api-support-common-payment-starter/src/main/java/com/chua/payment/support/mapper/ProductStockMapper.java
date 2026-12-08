package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.entity.ProductStock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 商品库存 Mapper。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Mapper
public interface ProductStockMapper extends BaseMapper<ProductStock> {

    /**
     * 原子增减库存；数量不足时返回 0，不产生负库存。
     *
     * @param productId 商品标识
     * @param delta     增减量（正数入库、负数出库）
     * @return 影响行数
     */
    @Update("UPDATE pay_product_stock SET pay_product_stock_quantity = pay_product_stock_quantity + #{delta}, "
            + "pay_product_stock_updated_at = NOW() "
            + "WHERE pay_product_stock_product_id = #{productId} AND pay_product_stock_quantity + #{delta} >= 0")
    int adjust(@Param("productId") Long productId, @Param("delta") BigDecimal delta);
}
