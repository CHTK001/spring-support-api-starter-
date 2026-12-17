package com.chua.payment.support.stat;

import com.chua.payment.support.stat.PaymentStatMetricValue;
import com.chua.payment.support.stat.PaymentStatSnapshot;
import java.time.LocalDateTime;
import java.util.List;

public record PaymentStatSummaryVO(String menu, LocalDateTime computedAt, List<PaymentStatMetricValue> metrics) {
    public static PaymentStatSummaryVO of(PaymentStatSnapshot snapshot) {
        return new PaymentStatSummaryVO(snapshot.menuKey(), snapshot.computedAt(), snapshot.metrics());
    }
}

