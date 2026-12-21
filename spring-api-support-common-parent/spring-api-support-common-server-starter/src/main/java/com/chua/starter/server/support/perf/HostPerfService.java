package com.chua.starter.server.support.perf;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.enums.ShellDialect;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfCollectorRegistry;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.spi.impl.LocalOshiProvider;
import com.chua.starter.server.support.util.HostPlatforms;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 主机性能扩展快照服务（perf 门户，跨平台、跨通道）。
 *
 * <p>门户本身不实现采集，只做「平台判定 → 选采集器 → 缓存 / 单飞合并」：</p>
 * <ul>
 *   <li>本机 Windows / Linux / macOS：优先 SPI {@link HostPerfCollector} 的 {@code native}
 *       实现（原生动态库 {@code SysInformerSpi.call("perf.snapshot")}，Rust cdylib 三平台同一套契约）；
 *       不可用时回落常驻代理（Windows {@code WindowsPerfAgent} / Linux {@code LinuxPerfAgent}）
 *       或本机 macOS 脚本探针；</li>
 *   <li>远程 Windows：{@code windows-probe}（上传并执行 PowerShell 探针，缓存下限 15s）；</li>
 *   <li>远程 Linux：{@code linux-shell}（经通道执行 POSIX 探针脚本并由 Java 解析）；</li>
 *   <li>远程 macOS：{@code macos-shell}（经通道执行 macOS 探针脚本并由 Java 解析）；</li>
 *   <li>平台未知：返回明确失败原因，不返回空壳快照。</li>
 * </ul>
 *
 * <p>远程通道每次采集需要一次远端命令往返（约 1~3 秒），按 {@code plugin.server.perf.interval-ms}
 * 做每主机短 TTL 缓存并合并并发请求；本机原生采集同理（Windows WMI 查询在繁忙机器上可达数秒）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
public class HostPerfService {

    /**
     * 本机快照首次冷启动的最长等待（毫秒）
     */
    private static final long LOCAL_WAIT_MS = 4500L;

    /**
     * 远程缓存最小 TTL（毫秒）
     */
    private static final long MIN_TTL_MS = 1500L;

    /**
     * 远程 Windows 探针缓存下限（毫秒）：一次 WMI 单次采集约 5~10 秒，缓存太短会连续压目标机
     */
    private static final long REMOTE_WIN_MIN_TTL_MS = 15_000L;

    /**
     * 本机采集缓存下限（毫秒）：原生 Windows 采集走多次 WMI 查询，避免每次请求都现采
     */
    private static final long LOCAL_MIN_TTL_MS = 3000L;

    /**
     * 本机 Windows 常驻采集代理（native 采集器不可用时的回落）
     */
    private final WindowsPerfAgent windowsPerfAgent;

    /**
     * 本机 Linux 常驻采集代理（native 采集器不可用时的回落）
     */
    private final LinuxPerfAgent linuxPerfAgent;

    /**
     * 性能扩展采集器 SPI 注册表
     */
    private final HostPerfCollectorRegistry collectors;

    /**
     * 采集间隔（毫秒），同时作为快照缓存 TTL 的基准
     */
    private final long intervalMs;

    /**
     * 远程快照缓存：hostId → 缓存项
     */
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    /**
     * 远程每主机采集锁（合并并发请求）
     */
    private final Map<Long, Object> locks = new ConcurrentHashMap<>();

    /**
     * 本机快照缓存：平台 → 缓存项
     */
    private final Map<String, Cached> localCache = new ConcurrentHashMap<>();

    /**
     * 本机采集锁（合并并发请求）
     */
    private final Map<String, Object> localLocks = new ConcurrentHashMap<>();

    public HostPerfService(WindowsPerfAgent windowsPerfAgent,
                           LinuxPerfAgent linuxPerfAgent,
                           HostPerfCollectorRegistry collectors,
                           @Value("${plugin.server.perf.interval-ms:2500}") long intervalMs) {
        this.windowsPerfAgent = windowsPerfAgent;
        this.linuxPerfAgent = linuxPerfAgent;
        this.collectors = collectors;
        this.intervalMs = Math.max(800L, intervalMs);
    }

    /**
     * 采集指定主机的性能扩展快照。
     *
     * @param host     目标主机
     * @param provider 路由到的采集通道
     * @return 快照；通道/平台不支持时失败并给出可读原因
     */
    public ReturnResult<PerfSnapshotVO> snapshot(MsServerHost host, SystemInfoProvider provider) {
        if (host == null || provider == null) {
            return ReturnResult.error("缺少目标主机或采集通道");
        }
        if (provider instanceof LocalOshiProvider) {
            return localSnapshot();
        }
        String platform = resolvePlatform(host, provider);
        if (HostPlatforms.WINDOWS.equals(platform)) {
            HostPerfContext ctx = HostPerfContext.remote(host, provider, platform);
            return cached(host, Math.max(REMOTE_WIN_MIN_TTL_MS, intervalMs), () -> collectRemote(ctx));
        }
        if (HostPlatforms.LINUX.equals(platform) || HostPlatforms.MACOS.equals(platform)) {
            HostPerfContext ctx = HostPerfContext.remote(host, provider, platform);
            return cached(host, Math.max(MIN_TTL_MS, intervalMs), () -> collectRemote(ctx));
        }
        return ReturnResult.error("无法识别目标主机操作系统平台（当前通道："
                + provider.getClass().getSimpleName() + "），暂不能采集性能扩展快照");
    }

    /* ==================== 本机 ==================== */

    /**
     * 本机快照：按宿主操作系统分派到 SPI 采集器（native 优先），失败回落常驻代理。
     *
     * @return 快照
     */
    private ReturnResult<PerfSnapshotVO> localSnapshot() {
        String platform = currentOsPlatform();
        if (platform.isEmpty()) {
            return ReturnResult.error("性能扩展采集仅支持 Windows / Linux / macOS（当前宿主："
                    + System.getProperty("os.name") + "）");
        }
        long ttl = Math.max(LOCAL_MIN_TTL_MS, intervalMs);
        Cached hit = localCache.get(platform);
        if (hit != null && System.currentTimeMillis() - hit.at() < hit.ttl()) {
            return toResult(hit);
        }
        Object lock = localLocks.computeIfAbsent(platform, k -> new Object());
        synchronized (lock) {
            hit = localCache.get(platform);
            long now = System.currentTimeMillis();
            if (hit != null && now - hit.at() < hit.ttl()) {
                return toResult(hit);
            }
            ReturnResult<PerfSnapshotVO> result = collectLocal(platform);
            long cost = System.currentTimeMillis() - now;
            // 缓存时长随采集耗时自适应：原生 Windows 采集走多次 WMI 查询，繁忙机器上单次可达数秒；
            // 采样越慢缓存越久（上限 30s），避免页面轮询把 WMI 打成连续重负载。
            long usedTtl = Math.max(ttl, Math.min(30_000L, cost * 2));
            if (result != null && result.isOk() && result.getData() != null) {
                localCache.put(platform, new Cached(result.getData(), null, now, usedTtl));
            } else {
                String msg = result == null ? "采集失败" : (result.getMsg() == null ? "采集失败" : result.getMsg());
                localCache.put(platform, new Cached(null, msg, now, usedTtl));
            }
            return result;
        }
    }

    /**
     * 当前宿主操作系统平台标识。
     *
     * @return WINDOWS / LINUX / MACOS；其它系统返回空串
     */
    static String currentOsPlatform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return HostPlatforms.WINDOWS;
        }
        if (os.contains("linux")) {
            return HostPlatforms.LINUX;
        }
        if (os.contains("mac") || os.contains("darwin")) {
            return HostPlatforms.MACOS;
        }
        return "";
    }

    /**
     * 本机采集：依次尝试支持本机的 SPI 采集器，全部失败后回落常驻代理。
     *
     * @param platform 平台标识
     * @return 采集结果
     */
    private ReturnResult<PerfSnapshotVO> collectLocal(String platform) {
        HostPerfContext ctx = HostPerfContext.local(platform);
        List<String> tried = new ArrayList<>();
        for (HostPerfCollector collector : collectors.ordered()) {
            try {
                if (!collector.supports(ctx)) {
                    continue;
                }
                PerfSnapshotVO snap = collector.collect(ctx);
                if (snap != null) {
                    return ReturnResult.ok(snap);
                }
                tried.add(collector.name() + ": 空结果");
            } catch (Exception e) {
                String msg = brief(e);
                tried.add(collector.name() + ": " + msg);
                log.debug("本机性能采集器 {} 失败: {}", collector.name(), msg);
            }
        }
        if (HostPlatforms.WINDOWS.equals(platform)) {
            PerfSnapshotVO snap = windowsPerfAgent.snapshot(LOCAL_WAIT_MS);
            if (snap != null) {
                return ReturnResult.ok(snap);
            }
            tried.add("windows-agent: " + windowsPerfAgent.unavailableReason());
        } else if (HostPlatforms.LINUX.equals(platform)) {
            PerfSnapshotVO snap = linuxPerfAgent.snapshot(LOCAL_WAIT_MS);
            if (snap != null) {
                return ReturnResult.ok(snap);
            }
            tried.add("linux-agent: " + linuxPerfAgent.unavailableReason());
        }
        return ReturnResult.error("本机性能扩展采集失败（" + String.join("；", tried) + "）");
    }

    /* ==================== 远程 ==================== */

    /**
     * 远程采集：依次尝试支持该平台的 SPI 采集器，全部失败时抛出带明细的异常。
     *
     * @param ctx 上下文
     * @return 快照
     */
    private PerfSnapshotVO collectRemote(HostPerfContext ctx) {
        List<String> tried = new ArrayList<>();
        for (HostPerfCollector collector : collectors.ordered()) {
            try {
                if (!collector.supports(ctx)) {
                    continue;
                }
                PerfSnapshotVO snap = collector.collect(ctx);
                if (snap != null) {
                    return snap;
                }
                tried.add(collector.name() + ": 空结果");
            } catch (Exception e) {
                String msg = brief(e);
                tried.add(collector.name() + ": " + msg);
                log.debug("远程性能采集器 {} 失败（host={}）: {}", collector.name(), ctx.host() == null ? null : ctx.host().getId(), msg);
            }
        }
        throw new IllegalStateException("没有可用的性能采集器（" + ctx.platform() + "）: " + String.join("；", tried));
    }

    /**
     * 解析目标主机平台：优先通道的 {@code platform(host)}，其次台账 os_type，最后按 shell 方言推断。
     *
     * @param host     主机
     * @param provider 通道
     * @return 平台标识（WINDOWS / LINUX / MACOS / 空串）
     */
    private static String resolvePlatform(MsServerHost host, SystemInfoProvider provider) {
        String p = "";
        try {
            p = HostPlatforms.normalize(provider.platform(host));
        } catch (Exception ignored) {
            // 个别通道取平台失败时走后备判断
        }
        if (!p.isEmpty()) {
            return p;
        }
        p = HostPlatforms.normalize(host.getServerHostOsType());
        if (!p.isEmpty()) {
            return p;
        }
        try {
            ShellDialect dialect = provider.shellDialect(host);
            if (dialect == ShellDialect.POWERSHELL) {
                return HostPlatforms.WINDOWS;
            }
            if (dialect == ShellDialect.SH) {
                return HostPlatforms.LINUX;
            }
        } catch (Exception ignored) {
            // 无法判断时返回空串
        }
        return "";
    }

    /* ==================== 缓存 ==================== */

    /**
     * 一次采集结果缓存。
     *
     * @param snapshot 成功快照（失败为 null）
     * @param error    失败原因（成功为 null）
     * @param at       采集时刻（毫秒）
     * @param ttl      本条缓存的有效时长（毫秒；本机缓存按采集耗时自适应，远程为固定 TTL）
     */
    private record Cached(PerfSnapshotVO snapshot, String error, long at, long ttl) {
    }

    private static ReturnResult<PerfSnapshotVO> toResult(Cached hit) {
        return hit.snapshot() != null ? ReturnResult.ok(hit.snapshot()) : ReturnResult.error(hit.error());
    }

    /**
     * 远程采集：命中未过期缓存直接返回；并发请求在同一主机锁上合并。
     *
     * @param host   主机
     * @param ttl    缓存时长（毫秒）
     * @param probe  采集动作
     * @return 快照
     */
    private ReturnResult<PerfSnapshotVO> cached(MsServerHost host, long ttl, ProbeCall probe) {
        Long hostId = host.getId();
        if (hostId == null) {
            return runProbe(probe);
        }
        Cached hit = cache.get(hostId);
        if (hit != null && System.currentTimeMillis() - hit.at() < hit.ttl()) {
            return toResult(hit);
        }
        Object lock = locks.computeIfAbsent(hostId, k -> new Object());
        synchronized (lock) {
            hit = cache.get(hostId);
            long now = System.currentTimeMillis();
            if (hit != null && now - hit.at() < hit.ttl()) {
                return toResult(hit);
            }
            ReturnResult<PerfSnapshotVO> result = runProbe(probe);
            if (result != null && result.isOk() && result.getData() != null) {
                cache.put(hostId, new Cached(result.getData(), null, now, ttl));
            } else {
                String msg = result == null ? "采集失败" : (result.getMsg() == null ? "采集失败" : result.getMsg());
                cache.put(hostId, new Cached(null, msg, now, ttl));
            }
            return result;
        }
    }

    private ReturnResult<PerfSnapshotVO> runProbe(ProbeCall probe) {
        try {
            PerfSnapshotVO snap = probe.call();
            if (snap == null) {
                return ReturnResult.error("性能扩展探针未返回数据");
            }
            return ReturnResult.ok(snap);
        } catch (Exception e) {
            return ReturnResult.error(brief(e));
        }
    }

    /**
     * 远程采集动作。
     */
    @FunctionalInterface
    private interface ProbeCall {
        /**
         * 执行一次采集。
         *
         * @return 快照
         * @throws Exception 采集失败
         */
        PerfSnapshotVO call() throws Exception;
    }

    /* ==================== 工具 ==================== */

    /**
     * POSIX 单引号转义（保留给既有测试与调用方）。
     *
     * @param text 原文
     * @return 可安全拼进 sh 命令的片段（含外层单引号）
     */
    static String shQuote(String text) {
        String s = text == null ? "" : text;
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static String brief(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return msg.length() > 220 ? msg.substring(0, 220) + "…" : msg;
    }
}
