package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存设置入参。
 *
 * @param quantity    当前库存数量
 * @param safetyStock 安全库存阈值
 * @param reason      变更原因
 * @author CH
 * @since 4.0.0.51
 */
public record StockSetCommand(BigDecimal quantity, BigDecimal safetyStock, String reason) implements Serializable {
    private static final long serialVersionUID = 1L;
}
