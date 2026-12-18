/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.conditions.Wrapper
 *  com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper
 *  lombok.Generated
 *  org.springframework.stereotype.Service
 */
package com.chua.starter.server.support.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.server.support.entity.MsServerPushConfig;
import com.chua.starter.server.support.mapper.MsServerPushConfigMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.Generated;
import org.springframework.stereotype.Service;

@Service
public class PushConfigService {
    public static final long DEFAULT_INTERVAL_MS = 30000L;
    public static final long MIN_INTERVAL_MS = 3000L;
    public static final String SECTION_SUMMARY = "summary";
    public static final List<String> SECTIONS = List.of("summary", "processes", "ports", "services", "disks", "network", "gpus", "sensors", "memory-modules", "disk-io", "batteries", "perf", "startup");
    public static final List<String> DETAIL_SECTIONS = SECTIONS.stream().filter(section -> !SECTION_SUMMARY.equals(section)).toList();
    private final MsServerPushConfigMapper mapper;
    private static final long CACHE_TTL_MS = 5000L;
    private final ConcurrentMap<String, Cached> cache = new ConcurrentHashMap<String, Cached>();

    public MsServerPushConfig effective(Long hostId, String section) {
        if (hostId == null || section == null) {
            return null;
        }
        String key = hostId + ":" + section;
        Cached cached = (Cached)this.cache.get(key);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.at() < 5000L) {
            return cached.config();
        }
        MsServerPushConfig host = this.find(hostId, section);
        MsServerPushConfig resolved = host != null ? host : this.find(0L, section);
        this.cache.put(key, new Cached(resolved, now));
        return resolved;
    }

    private MsServerPushConfig find(Long hostId, String section) {
        if (hostId == null || section == null) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<MsServerPushConfig>()
                .eq(MsServerPushConfig::getHostId, hostId)
                .eq(MsServerPushConfig::getSection, section)
                .last("limit 1"));
    }

    public boolean enabled(Long hostId, String section) {
        MsServerPushConfig config = this.effective(hostId, section);
        if (config == null || config.getEnabled() == null) {
            return SECTION_SUMMARY.equals(section);
        }
        return config.getEnabled() == 1;
    }

    public long intervalMs(Long hostId, String section) {
        MsServerPushConfig config = this.effective(hostId, section);
        long value = config == null || config.getIntervalMs() == null ? 30000L : config.getIntervalMs();
        return Math.max(3000L, value);
    }

    public void save(Long hostId, String section, boolean enabled, long intervalMs) {
        if (hostId == null || section == null) {
            return;
        }
        MsServerPushConfig config = this.find(hostId, section);
        if (config == null) {
            config = new MsServerPushConfig();
            config.setHostId(hostId);
            config.setSection(section);
            config.setEnabled(enabled ? 1 : 0);
            config.setIntervalMs(Math.max(3000L, intervalMs));
            this.mapper.insert(config);
        } else {
            config.setEnabled(enabled ? 1 : 0);
            config.setIntervalMs(Math.max(3000L, intervalMs));
            this.mapper.updateById(config);
        }
        this.invalidate(hostId, section);
    }

    public void invalidate(Long hostId, String section) {
        if (section == null) {
            this.cache.clear();
            return;
        }
        if (hostId == null || hostId == 0L) {
            this.cache.clear();
            return;
        }
        this.cache.remove(hostId + ":" + section);
        this.cache.remove("0:" + section);
    }

    public boolean isSupportedSection(String section) {
        return section != null && SECTIONS.contains(section);
    }

    public String labelOf(String section) {
        if (section == null) {
            return "";
        }
        return switch (section) {
            case SECTION_SUMMARY -> "资源摘要";
            case "processes" -> "进程";
            case "ports" -> "监听端口";
            case "services" -> "服务";
            case "disks" -> "磁盘";
            case "network" -> "网络";
            case "perf" -> "性能";
            case "startup" -> "启动项";
            default -> section;
        };
    }

    public static String formatIntervalSeconds(long intervalMs) {
        long safe = Math.max(3000L, intervalMs);
        BigDecimal seconds = BigDecimal.valueOf(safe).divide(BigDecimal.valueOf(1000L), 1, RoundingMode.HALF_UP).stripTrailingZeros();
        return seconds.toPlainString();
    }

    @Generated
    public PushConfigService(MsServerPushConfigMapper mapper) {
        this.mapper = mapper;
    }

    private record Cached(MsServerPushConfig config, long at) {
    }
}

