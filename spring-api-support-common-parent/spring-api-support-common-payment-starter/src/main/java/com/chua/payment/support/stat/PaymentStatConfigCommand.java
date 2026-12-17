package com.chua.payment.support.stat;

import java.util.List;

public record PaymentStatConfigCommand(String menuKey, List<String> metricKeys, String windowType, Integer intervalSeconds, Boolean enabled) {
}

