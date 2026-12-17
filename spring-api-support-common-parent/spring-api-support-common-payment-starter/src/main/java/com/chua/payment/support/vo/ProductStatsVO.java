package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;

public record ProductStatsVO(long total, long enabledCount, long pendingCount, BigDecimal averageDiscount, long saleCount, BigDecimal saleAmount) implements Serializable
{
    private static final long serialVersionUID = 1L;
}

