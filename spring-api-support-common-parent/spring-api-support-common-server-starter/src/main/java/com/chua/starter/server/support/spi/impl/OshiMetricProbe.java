/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.spi.annotations.Spi
 *  com.chua.spring.support.configuration.SpringBeanUtils
 */
package com.chua.starter.server.support.spi.impl;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.server.support.model.HostInfoVO;
import com.chua.starter.server.support.service.LocalSystemInfoService;
import com.chua.starter.server.support.spi.LocalMetricProbe;

@Spi(value={"oshi"}, order=100)
public class OshiMetricProbe
implements LocalMetricProbe {
    private static final String OSHI_BEAN = "localSystemInfoServiceImpl";

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public double cpuPercent() {
        try {
            return this.oshi().getCpuPercent();
        }
        catch (Throwable e) {
            return -1.0;
        }
    }

    @Override
    public long memoryTotal() {
        try {
            HostInfoVO info = this.oshi().getHostInfo(false);
            return info.getMemoryTotalMb() == null ? 0L : info.getMemoryTotalMb() * 1024L * 1024L;
        }
        catch (Throwable e) {
            return 0L;
        }
    }

    @Override
    public long memoryUsed() {
        try {
            HostInfoVO info = this.oshi().getHostInfo(false);
            return info.getMemoryUsedMb() == null ? 0L : info.getMemoryUsedMb() * 1024L * 1024L;
        }
        catch (Throwable e) {
            return 0L;
        }
    }

    @Override
    public String source() {
        return "oshi";
    }

    private LocalSystemInfoService oshi() {
        return (LocalSystemInfoService)SpringBeanUtils.getBean((String)OSHI_BEAN, LocalSystemInfoService.class);
    }
}

