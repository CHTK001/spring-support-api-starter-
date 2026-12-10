/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.spi;

public interface LocalMetricProbe {
    public boolean available();

    public double cpuPercent();

    public long memoryTotal();

    public long memoryUsed();

    public String source();
}

