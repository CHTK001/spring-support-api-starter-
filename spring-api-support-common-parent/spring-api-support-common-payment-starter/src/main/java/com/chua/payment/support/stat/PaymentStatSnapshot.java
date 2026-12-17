package com.chua.payment.support.stat;

import com.chua.payment.support.stat.PaymentStatMetricValue;
import java.time.LocalDateTime;
import java.util.List;

public record PaymentStatSnapshot(String menuKey, LocalDateTime computedAt, List<PaymentStatMetricValue> metrics) {
    public PaymentStatSnapshot {
        metrics = metrics == null ? List.of() : List.copyOf(metrics);
    }
}

