/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.nativeapi.MetricsNativeSpi
 *  com.chua.common.support.nativeapi.NativeServices
 *  com.chua.common.support.spi.ServiceProvider
 *  com.fasterxml.jackson.databind.JsonNode
 *  com.fasterxml.jackson.databind.ObjectMapper
 *  com.fasterxml.jackson.databind.node.ObjectNode
 *  lombok.Generated
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.beans.factory.annotation.Qualifier
 *  org.springframework.context.annotation.Primary
 *  org.springframework.stereotype.Service
 */
package com.chua.starter.server.support.service;

import com.chua.common.support.nativeapi.MetricsNativeSpi;
import com.chua.common.support.nativeapi.NativeServices;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.server.support.enums.MetricSource;
import com.chua.starter.server.support.model.DiskRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.HostInfoVO;
import com.chua.starter.server.support.model.NetProcessRowVO;
import com.chua.starter.server.support.model.NetworkInterfaceRowVO;
import com.chua.starter.server.support.model.ProcessRowVO;
import com.chua.starter.server.support.model.ProcessSummaryVO;
import com.chua.starter.server.support.model.ServiceRowVO;
import com.chua.starter.server.support.service.LocalSystemInfoService;
import com.chua.starter.server.support.software.SoftwareInstanceVO;
import com.chua.starter.server.support.spi.LocalMetricProbe;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Primary
@Service
public class LocalMetricFacade
implements LocalSystemInfoService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(LocalMetricFacade.class);
    private static final long SNAPSHOT_TTL_MS = 800L;
    private final LocalSystemInfoService delegate;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile MetricsNativeSpi metrics;
    private volatile LocalMetricProbe probe;
    private volatile boolean metricsStarted;
    private volatile JsonNode cachedSnapshot;
    private volatile long cachedAt;

    public LocalMetricFacade(@Qualifier(value="localSystemInfoServiceImpl") LocalSystemInfoService delegate) {
        this.delegate = delegate;
    }

    public MetricSource resolve() {
        if (LocalMetricFacade.isWindows()) {
            return this.probe() != null ? MetricSource.SYSINFORMER : MetricSource.OSHI;
        }
        return this.metrics() != null ? MetricSource.METRICS : MetricSource.OSHI;
    }

    @Override
    public HostInfoVO getHostInfo(boolean includePublicIp) {
        HostInfoVO info = this.delegate.getHostInfo(includePublicIp);
        if (LocalMetricFacade.isWindows()) {
            this.applyProbe(info);
            return info;
        }
        JsonNode snapshot = this.snapshot();
        if (snapshot == null) {
            return info;
        }
        JsonNode cpu = snapshot.path("cpu");
        if (cpu.has("usage")) {
            info.setCpuPercent(LocalMetricFacade.round(cpu.get("usage").asDouble()));
        }
        JsonNode memory = snapshot.path("memory");
        long total = memory.path("total").asLong(0L);
        long used = memory.path("used").asLong(0L);
        if (total > 0L) {
            info.setMemoryTotalMb(total / 1024L / 1024L);
            info.setMemoryUsedMb(used / 1024L / 1024L);
            info.setMemoryUsed(used);
            info.setMemoryUsage(LocalMetricFacade.round((double)used * 100.0 / (double)total));
        }
        return info;
    }

    @Override
    public double getCpuPercent() {
        double usage;
        if (LocalMetricFacade.isWindows()) {
            LocalMetricProbe current = this.probe();
            double usage2 = current == null ? -1.0 : current.cpuPercent();
            return usage2 >= 0.0 ? LocalMetricFacade.round(usage2) : this.delegate.getCpuPercent();
        }
        JsonNode snapshot = this.snapshot();
        if (snapshot != null && (usage = snapshot.path("cpu").path("usage").asDouble(-1.0)) >= 0.0) {
            return LocalMetricFacade.round(usage);
        }
        return this.delegate.getCpuPercent();
    }

    @Override
    public List<DiskRowVO> getDisks() {
        return this.delegate.getDisks();
    }

    @Override
    public List<ProcessRowVO> getProcesses(String keyword, int limit) {
        return this.delegate.getProcesses(keyword, limit);
    }

    @Override
    public ProcessSummaryVO getProcessSummary() {
        return this.delegate.getProcessSummary();
    }

    @Override
    public List<ServiceRowVO> getServices() {
        return this.delegate.getServices();
    }

    @Override
    public List<NetworkInterfaceRowVO> getNetworkInterfaces() {
        return this.delegate.getNetworkInterfaces();
    }

    @Override
    public List<NetProcessRowVO> getNetworkConnections() {
        return this.delegate.getNetworkConnections();
    }

    @Override
    public List<EnvVarVO> getEnvVars() {
        return this.delegate.getEnvVars();
    }

    @Override
    public double[] getDiskIoKbs() {
        return this.delegate.getDiskIoKbs();
    }

    @Override
    public double[] getNetworkThroughputKbs() {
        return this.delegate.getNetworkThroughputKbs();
    }

    @Override
    public List<SoftwareInstanceVO> getSoftware() {
        return this.delegate.getSoftware();
    }

    private JsonNode snapshot() {
        if (LocalMetricFacade.isWindows()) {
            return null;
        }
        long now = System.currentTimeMillis();
        JsonNode cached = this.cachedSnapshot;
        if (cached != null && now - this.cachedAt < 800L) {
            return cached;
        }
        JsonNode parsed = this.metricsSnapshot();
        if (parsed == null) {
            return null;
        }
        this.cachedSnapshot = parsed;
        this.cachedAt = now;
        return parsed;
    }

    private void applyProbe(HostInfoVO info) {
        LocalMetricProbe current = this.probe();
        if (current == null) {
            return;
        }
        double cpu = current.cpuPercent();
        if (cpu >= 0.0) {
            info.setCpuPercent(LocalMetricFacade.round(cpu));
        }
        long total = current.memoryTotal();
        long used = current.memoryUsed();
        if (total > 0L) {
            info.setMemoryTotalMb(total / 1024L / 1024L);
            info.setMemoryUsedMb(used / 1024L / 1024L);
            info.setMemoryUsed(used);
            info.setMemoryUsage(LocalMetricFacade.round((double)used * 100.0 / (double)total));
        }
    }

    private LocalMetricProbe probe() {
        LocalMetricProbe cached = this.probe;
        if (cached != null) {
            return cached;
        }
        LocalMetricProbe found = (LocalMetricProbe)ServiceProvider.of(LocalMetricProbe.class).getPriority();
        if (found != null) {
            this.probe = found;
        }
        return found;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private JsonNode metricsSnapshot() {
        MetricsNativeSpi spi = this.metrics();
        if (spi == null) {
            return null;
        }
        try {
            JsonNode raw;
            if (!this.metricsStarted) {
                LocalMetricFacade localMetricFacade = this;
                synchronized (localMetricFacade) {
                    if (!this.metricsStarted) {
                        spi.start(1000L);
                        this.metricsStarted = true;
                    }
                }
            }
            if ((raw = this.mapper.readTree(spi.poll())) == null) {
                return null;
            }
            double sum = 0.0;
            int count = 0;
            for (JsonNode core : raw.path("cpu_cores")) {
                sum += core.path("usage").asDouble(0.0);
                ++count;
            }
            ObjectNode root = this.mapper.createObjectNode();
            ObjectNode cpu = root.putObject("cpu");
            cpu.put("usage", count == 0 ? -1.0 : sum / (double)count);
            ObjectNode memory = root.putObject("memory");
            JsonNode slots = raw.path("memory_slots");
            long total = 0L;
            long used = 0L;
            for (JsonNode slot : slots) {
                total += slot.path("total").asLong(0L);
                used += slot.path("used").asLong(0L);
            }
            memory.put("total", total);
            memory.put("used", used);
            return root;
        }
        catch (Exception e) {
            log.debug("[metrics] native 快照失败: {}", (Object)e.getMessage());
            return null;
        }
    }

    private MetricsNativeSpi metrics() {
        MetricsNativeSpi cached = this.metrics;
        if (cached != null) {
            return cached;
        }
        MetricsNativeSpi found = (MetricsNativeSpi)NativeServices.get(MetricsNativeSpi.class);
        if (found != null) {
            this.metrics = found;
        }
        return found;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    private static double round(double value) {
        return (double)Math.round(value * 100.0) / 100.0;
    }
}

