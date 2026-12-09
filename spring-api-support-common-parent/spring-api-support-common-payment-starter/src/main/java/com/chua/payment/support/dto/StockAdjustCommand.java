package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存调整入参（正数入库 / 负数出库）。
 *
 * @param delta     增减量
 * @param reason    调整原因
 * @param requestId 幂等键（可选）；同一键重复提交只生效一次
 * @author CH
 * @since 4.0.0.51
 */
public record StockAdjustCommand(BigDecimal delta, String reason, String requestId) implements Serializable {
    private static final long serialVersionUID = 1L;
}
