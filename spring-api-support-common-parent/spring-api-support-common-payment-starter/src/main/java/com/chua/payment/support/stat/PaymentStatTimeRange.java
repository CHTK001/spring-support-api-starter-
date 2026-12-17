package com.chua.payment.support.stat;

import java.time.LocalDateTime;

public record PaymentStatTimeRange(LocalDateTime start, LocalDateTime end) {
    public boolean unlimited() {
        return this.start == null && this.end == null;
    }
}

