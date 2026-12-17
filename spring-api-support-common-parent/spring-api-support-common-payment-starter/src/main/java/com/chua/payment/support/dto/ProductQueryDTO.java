package com.chua.payment.support.dto;

import java.io.Serializable;

public record ProductQueryDTO(Integer page, Integer size, String keyword, Long merchantId, String status, Boolean discounted, String auditStatus, Long creatorId) implements Serializable
{
    private static final long serialVersionUID = 1L;

    public ProductQueryDTO(Integer page, Integer size, String keyword, Long merchantId, String status, Boolean discounted) {
        this(page, size, keyword, merchantId, status, discounted, null, null);
    }

    public int pageNum() {
        return this.page == null || this.page < 1 ? 1 : this.page;
    }

    public int pageSize() {
        return this.size == null || this.size < 1 ? 10 : Math.min(this.size, 200);
    }
}

