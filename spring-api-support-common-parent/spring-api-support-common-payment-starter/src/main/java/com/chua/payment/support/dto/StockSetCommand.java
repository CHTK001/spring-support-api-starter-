package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存设置入参。
 *
 * @param quantity    当前库存数量
 * @param safetyStock 安全库存阈值
 * @param reason      变更原因
 * @param requestId   幂等键（可选）；同一键重复提交只生效一次
 * @author CH
 * @since 4.0.0.51
 */
public record StockSetCommand(BigDecimal quantity, BigDecimal safetyStock, String reason, String requestId) implements Serializable {
    private static final long serialVersionUID = 1L;
}
