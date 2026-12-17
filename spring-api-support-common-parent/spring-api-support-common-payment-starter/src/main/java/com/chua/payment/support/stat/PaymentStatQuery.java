package com.chua.payment.support.stat;

import com.chua.payment.support.stat.PaymentStatWindow;
import java.util.List;

public record PaymentStatQuery(String menuKey, List<String> metricKeys, PaymentStatWindow window) {
    public PaymentStatQuery {
        metricKeys = metricKeys == null ? List.of() : List.copyOf(metricKeys);
    }
}

