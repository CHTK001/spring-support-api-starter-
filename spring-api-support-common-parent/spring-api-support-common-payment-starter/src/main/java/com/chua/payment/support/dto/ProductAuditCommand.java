package com.chua.payment.support.dto;

import java.io.Serializable;

public record ProductAuditCommand(String status, String remark) implements Serializable
{
    private static final long serialVersionUID = 1L;
}

