package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductPurchaseVO(Long id, String orderNo, String merchantName, String userName, String productName, BigDecimal unitPrice, Integer quantity, BigDecimal lineAmount, BigDecimal discountAmount, String source, LocalDateTime createdAt) implements Serializable
{
    private static final long serialVersionUID = 1L;
}

