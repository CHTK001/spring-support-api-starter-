package com.chua.payment.support.stat;

import com.chua.payment.support.stat.PaymentStatTimeRange;
import java.time.LocalDate;

public enum PaymentStatWindow {
    TODAY("\u4eca\u65e5"),
    LAST_7_DAYS("\u8fd17\u5929"),
    ALL("\u5168\u90e8");

    private final String label;

    private PaymentStatWindow(String label) {
        this.label = label;
    }

    public String label() {
        return this.label;
    }

    public static boolean supports(String value) {
        return PaymentStatWindow.parse(value) != null;
    }

    public static PaymentStatWindow from(String value) {
        PaymentStatWindow window = PaymentStatWindow.parse(value);
        return window == null ? TODAY : window;
    }

    public PaymentStatTimeRange range() {
        LocalDate today = LocalDate.now();
        return switch (this.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> new PaymentStatTimeRange(today.atStartOfDay(), today.plusDays(1L).atStartOfDay());
            case 1 -> new PaymentStatTimeRange(today.minusDays(6L).atStartOfDay(), today.plusDays(1L).atStartOfDay());
            case 2 -> new PaymentStatTimeRange(null, null);
        };
    }

    private static PaymentStatWindow parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        for (PaymentStatWindow window : PaymentStatWindow.values()) {
            if (!window.name().equalsIgnoreCase(normalized)) {
                continue;
            }
            return window;
        }
        return null;
    }
}

