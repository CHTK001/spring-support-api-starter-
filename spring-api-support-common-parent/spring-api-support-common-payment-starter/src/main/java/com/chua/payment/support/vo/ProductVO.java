package com.chua.payment.support.vo;

import com.chua.payment.support.vo.ProductDiscountRuleVO;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductVO(Long id, String productNo, String name, String description, BigDecimal unitPrice, BigDecimal discountRate, String status, List<String> merchantNames, LocalDateTime createdAt, LocalDateTime updatedAt, String unit, List<String> images, String creatorName, String ownerName, String auditStatus, String auditRemark, LocalDateTime auditedAt, Long saleCount, BigDecimal saleAmount, List<ProductDiscountRuleVO> discountRules, BigDecimal activeDiscountRate, BigDecimal stockQuantity, String stockStatus) implements Serializable
{
    private static final long serialVersionUID = 1L;
}

