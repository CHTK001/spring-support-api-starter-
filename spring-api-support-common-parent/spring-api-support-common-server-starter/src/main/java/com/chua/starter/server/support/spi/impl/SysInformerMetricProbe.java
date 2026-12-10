/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.nativeapi.NativeServices
 *  com.chua.common.support.nativeapi.SysInformerSpi
 *  com.chua.common.support.spi.annotations.Spi
 *  com.fasterxml.jackson.databind.JsonNode
 *  com.fasterxml.jackson.databind.ObjectMapper
 *  lombok.Generated
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 */
package com.chua.starter.server.support.spi.impl;

import com.chua.common.support.nativeapi.NativeServices;
import com.chua.common.support.nativeapi.SysInformerSpi;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.spi.LocalMetricProbe;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Spi(value={"sysinformer"}, order=300, fallback=true)
public class SysInformerMetricProbe
implements LocalMetricProbe {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SysInformerMetricProbe.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile SysInformerSpi spi;

    @Override
    public boolean available() {
        return this.spi() != null;
    }

    @Override
    public double cpuPercent() {
        JsonNode data = this.snapshot();
        if (data == null) {
            return -1.0;
        }
        return data.path("cpu").path("usage").asDouble(-1.0);
    }

    @Override
    public long memoryTotal() {
        JsonNode data = this.snapshot();
        return data == null ? 0L : data.path("memory").path("total").asLong(0L);
    }

    @Override
    public long memoryUsed() {
        JsonNode data = this.snapshot();
        return data == null ? 0L : data.path("memory").path("used").asLong(0L);
    }

    @Override
    public String source() {
        return "sysinformer";
    }

    private JsonNode snapshot() {
        SysInformerSpi current = this.spi();
        if (current == null) {
            return null;
        }
        try {
            JsonNode root = this.mapper.readTree(current.call("system.snapshot", "{}"));
            if (root == null || !root.path("ok").asBoolean(false)) {
                return null;
            }
            return root.path("data");
        }
        catch (Throwable e) {
            log.debug("[metrics] sysinformer 探针失败: {}", (Object)e.getMessage());
            return null;
        }
    }

    private SysInformerSpi spi() {
        SysInformerSpi cached = this.spi;
        if (cached != null) {
            return cached;
        }
        SysInformerSpi found = (SysInformerSpi)NativeServices.get(SysInformerSpi.class);
        if (found != null) {
            this.spi = found;
        }
        return found;
    }
}

