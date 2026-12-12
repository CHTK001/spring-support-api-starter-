/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  lombok.Generated
 */
package com.chua.starter.server.support.enums;

import lombok.Generated;

public enum MetricSource {
    AUTO("AUTO", "自动"),
    SYSINFORMER("SYSINFORMER", "System Informer"),
    METRICS("METRICS", "metrics native"),
    OSHI("OSHI", "OSHI");

    private final String code;
    private final String desc;

    private MetricSource(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static MetricSource of(String code) {
        if (code == null || code.isBlank()) {
            return AUTO;
        }
        for (MetricSource value : MetricSource.values()) {
            if (!value.code.equalsIgnoreCase(code)) {
                continue;
            }
            return value;
        }
        return AUTO;
    }

    @Generated
    public String getCode() {
        return this.code;
    }

    @Generated
    public String getDesc() {
        return this.desc;
    }
}

