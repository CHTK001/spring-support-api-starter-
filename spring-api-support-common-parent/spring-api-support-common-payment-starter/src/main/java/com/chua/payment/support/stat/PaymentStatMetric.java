package com.chua.payment.support.stat;

public record PaymentStatMetric(String key, String label, String unit, String tone) {
    public PaymentStatMetric {
        key = key == null ? "" : key.trim();
        label = label == null || label.isBlank() ? key : label;
        unit = unit == null ? "" : unit;
        tone = tone == null || tone.isBlank() ? "neutral" : tone;
    }
}

