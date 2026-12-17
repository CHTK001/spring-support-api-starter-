package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductDTO(String productNo, String name, String description, BigDecimal unitPrice, BigDecimal discountRate, String status, List<Long> merchantIds, String unit, List<String> images, Long ownerId, String ownerName, List<ProductDiscountRuleDTO> discountRules) implements Serializable
{
    private static final long serialVersionUID = 1L;

    public record ProductDiscountRuleDTO(Long id, String name, LocalDateTime startTime, LocalDateTime endTime, BigDecimal discountRate, String status) implements Serializable
    {
    }
}

