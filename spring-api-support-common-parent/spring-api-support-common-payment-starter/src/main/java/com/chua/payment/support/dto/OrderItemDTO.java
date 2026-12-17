package com.chua.payment.support.dto;

import java.io.Serializable;

public record OrderItemDTO(Long productId, Integer quantity) implements Serializable
{
    private static final long serialVersionUID = 1L;
}
