package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存视图。
 *
 * @param id          库存标识
 * @param productId   商品标识
 * @param productName 商品名称
 * @param productNo   商品编码
 * @param quantity    实时数量
 * @param safetyStock 安全库存
 * @param status      OUT / LOW / NORMAL
 * @param updatedAt   更新时间
 * @author CH
 * @since 4.0.0.51
 */
public record ProductStockVO(
        Long id,
        Long productId,
        String productName,
        String productNo,
        BigDecimal quantity,
        BigDecimal safetyStock,
        String status,
        LocalDateTime updatedAt) implements Serializable {
    private static final long serialVersionUID = 1L;
}
