package com.chua.payment.support.stat;

import java.util.List;

public record PaymentStatConfigView(Long id, String menuKey, List<String> metricKeys, String windowType, Integer intervalSeconds, Boolean enabled, String remark) {
    public PaymentStatConfigView {
        metricKeys = metricKeys == null ? List.of() : List.copyOf(metricKeys);
    }
}

