package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 出入库记录视图。
 *
 * @param id            记录标识
 * @param productId     商品标识
 * @param productName   商品名称
 * @param productNo     商品编码
 * @param changeType    IN / OUT / SET
 * @param delta         增减量
 * @param beforeQuantity 变更前数量
 * @param afterQuantity  变更后数量
 * @param reason        原因
 * @param operator      操作人
 * @param createdAt     时间
 * @author CH
 * @since 4.0.0.51
 */
public record ProductStockLogVO(
        Long id,
        Long productId,
        String productName,
        String productNo,
        String changeType,
        BigDecimal delta,
        BigDecimal beforeQuantity,
        BigDecimal afterQuantity,
        String reason,
        String operator,
        LocalDateTime createdAt) implements Serializable {
    private static final long serialVersionUID = 1L;
}
