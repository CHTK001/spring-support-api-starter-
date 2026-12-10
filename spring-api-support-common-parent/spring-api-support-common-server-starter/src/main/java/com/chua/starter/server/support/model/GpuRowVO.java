/*
 * Decompiled with CFR 0.152.
 */
package com.chua.starter.server.support.model;

public record GpuRowVO(String vendor, String name, Long memoryTotal, Long memoryUsed, Double usage, Double temperatureC, Double powerW, String driverVersion) {
}

