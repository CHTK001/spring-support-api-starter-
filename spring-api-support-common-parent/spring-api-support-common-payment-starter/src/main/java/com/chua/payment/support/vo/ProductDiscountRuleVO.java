package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductDiscountRuleVO(Long id, Long productId, String name, LocalDateTime startTime, LocalDateTime endTime, BigDecimal discountRate, String status) implements Serializable
{
    private static final long serialVersionUID = 1L;
}

