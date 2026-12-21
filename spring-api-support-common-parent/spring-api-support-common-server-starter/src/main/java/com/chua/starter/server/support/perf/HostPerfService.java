package com.chua.starter.server.support.perf;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.connection.PowerShellCommand;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.enums.ShellDialect;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.spi.impl.AgentProvider;
import com.chua.starter.server.support.spi.impl.LocalOshiProvider;
import com.chua.starter.server.support.util.HostPlatforms;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 主机性能扩展快照服务（跨平台、跨通道）。
 *
 * <p>路由口径：</p>
 * <ul>
 *   <li>本机 Windows：读 {@link WindowsPerfAgent} 内存最新快照；</li>
 *   <li>本机 Linux：读 {@link LinuxPerfAgent} 内存最新快照；</li>
 *   <li>远程 Linux（SSH / Agent）：经通道 {@code exec} 跑 {@link LinuxPerfScript}，
 *       由 {@link LinuxPerfParser} 解析（与本地同一份解析器）；</li>
 *   <li>远程 Windows（SSH / WinRM / Agent）：上传并执行 {@link RemoteWinPerfProbe} 脚本，读一行 JSON；</li>
 *   <li>macOS / 平台未知：返回明确失败原因，不返回空壳快照。</li>
 * </ul>
 *
 * <p>远程通道每次采集需要一次远端命令往返（约 1~3 秒），按 {@code plugin.server.perf.interval-ms}
 * 做每主机短 TTL 缓存并合并并发请求，避免 REST 与 SSE 推送在同一窗口重复打到目标机。</p>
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
     * 远程 Windows 探针执行预算（秒）
     */
    private static final long REMOTE_WIN_TIMEOUT_SEC = 30L;

    /**
     * 远程 Linux 探针执行预算（秒）
     */
    private static final long REMOTE_LINUX_TIMEOUT_SEC = 25L;

    /**
     * 远程 Windows 探针脚本暂存目录（与通道已有 execViaFile 同口径）
     */
    private static final String WIN_TEMP_DIR = "C:\\Windows\\Temp";

    /**
     * 远程缓存最小 TTL（毫秒）
     */
    private static final long MIN_TTL_MS = 1500L;

    /**
     * 远程 Windows 探针缓存下限（毫秒）：一次 WMI 单次采集约 5~10 秒，缓存太短会连续压目标机
     */
    private static final long REMOTE_WIN_MIN_TTL_MS = 15_000L;

    /**
     * 解析探针输出（忽略脚本新增的未知字段）
     */
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 本机 Windows 常驻采集代理
     */
    private final WindowsPerfAgent windowsPerfAgent;

    /**
     * 本机 Linux 常驻采集代理
     */
    private final LinuxPerfAgent linuxPerfAgent;

    /**
     * 采集间隔（毫秒），同时作为远程快照缓存 TTL 的基准
     */
    private final long intervalMs;

    /**
     * 远程快照缓存：hostId → 缓存项
     */
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    /**
     * 每主机采集锁（合并并发请求）
     */
    private final Map<Long, Object> locks = new ConcurrentHashMap<>();

    /**
     * 已上传过探针脚本的主机（hostId:摘要）；目标机临时目录被清理时执行失败会自动重传一次
     */
    private final Set<String> uploaded = ConcurrentHashMap.newKeySet();

    /**
     * 远程探针脚本的 SHA-1 摘要（前 12 位）
     */
    private final String scriptDigest;

    public HostPerfService(WindowsPerfAgent windowsPerfAgent,
                           LinuxPerfAgent linuxPerfAgent,
                           @Value("${plugin.server.perf.interval-ms:2500}") long intervalMs) {
        this.windowsPerfAgent = windowsPerfAgent;
        this.linuxPerfAgent = linuxPerfAgent;
        this.intervalMs = Math.max(800L, intervalMs);
        this.scriptDigest = sha1Hex(RemoteWinPerfProbe.SCRIPT.getBytes(StandardCharsets.UTF_8)).substring(0, 12);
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
            return cached(host, Math.max(REMOTE_WIN_MIN_TTL_MS, intervalMs), () -> collectRemoteWindows(provider, host));
        }
        if (HostPlatforms.LINUX.equals(platform)) {
            return cached(host, Math.max(MIN_TTL_MS, intervalMs), () -> collectRemoteLinux(provider, host));
        }
        if (HostPlatforms.MACOS.equals(platform)) {
            return ReturnResult.error("性能扩展采集暂不支持 macOS 主机（当前通道："
                    + provider.getClass().getSimpleName() + "），该主机保持已有字段与「—」");
        }
        return ReturnResult.error("无法识别目标主机操作系统平台（当前通道："
                + provider.getClass().getSimpleName() + "），暂不能采集性能扩展快照");
    }

    /**
     * 本机快照：按宿主操作系统分派到常驻代理。
     *
     * @return 快照
     */
    private ReturnResult<PerfSnapshotVO> localSnapshot() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            PerfSnapshotVO snap = windowsPerfAgent.snapshot(LOCAL_WAIT_MS);
            return snap == null ? ReturnResult.error(windowsPerfAgent.unavailableReason()) : ReturnResult.ok(snap);
        }
        if (os.contains("linux")) {
            PerfSnapshotVO snap = linuxPerfAgent.snapshot(LOCAL_WAIT_MS);
            return snap == null ? ReturnResult.error(linuxPerfAgent.unavailableReason()) : ReturnResult.ok(snap);
        }
        return ReturnResult.error("性能扩展采集仅支持本机 Windows / Linux 通道（当前宿主：" + System.getProperty("os.name") + "）");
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
     * 一次远程采集结果缓存。
     *
     * @param snapshot 成功快照（失败为 null）
     * @param error    失败原因（成功为 null）
     * @param at       采集时刻（毫秒）
     */
    private record Cached(PerfSnapshotVO snapshot, String error, long at) {
    }

    /**
     * 远程采集：命中未过期缓存直接返回；并发请求在同一主机锁上合并。
     *
     * @param host   主机
     * @param source 来源标识
     * @param probe  采集动作
     * @return 快照
     */
    private ReturnResult<PerfSnapshotVO> cached(MsServerHost host, long ttl, ProbeCall probe) {
        Long hostId = host.getId();
        if (hostId == null) {
            return runProbe(probe);
        }
        Cached hit = cache.get(hostId);
        if (hit != null && System.currentTimeMillis() - hit.at() < ttl) {
            return hit.snapshot() != null ? ReturnResult.ok(hit.snapshot()) : ReturnResult.error(hit.error());
        }
        Object lock = locks.computeIfAbsent(hostId, k -> new Object());
        synchronized (lock) {
            hit = cache.get(hostId);
            long now = System.currentTimeMillis();
            if (hit != null && now - hit.at() < ttl) {
                return hit.snapshot() != null ? ReturnResult.ok(hit.snapshot()) : ReturnResult.error(hit.error());
            }
            ReturnResult<PerfSnapshotVO> result = runProbe(probe);
            if (result != null && result.isOk() && result.getData() != null) {
                cache.put(hostId, new Cached(result.getData(), null, now));
            } else {
                String msg = result == null ? "采集失败" : (result.getMsg() == null ? "采集失败" : result.getMsg());
                cache.put(hostId, new Cached(null, msg, now));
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
            String msg = e.getMessage();
            if (msg == null || msg.isBlank()) {
                msg = e.getClass().getSimpleName();
            }
            if (msg.length() > 220) {
                msg = msg.substring(0, 220) + "…";
            }
            return ReturnResult.error(msg);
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

    /* ==================== 远程 Linux ==================== */

    /**
     * 远程 Linux：经通道执行 POSIX 探针脚本并解析。
     *
     * @param provider 通道
     * @param host     主机
     * @return 快照
     */
    private PerfSnapshotVO collectRemoteLinux(SystemInfoProvider provider, MsServerHost host) {
        String cmd = "sh -c " + shQuote(LinuxPerfScript.SCRIPT);
        String out;
        try {
            out = provider.exec(host, cmd, REMOTE_LINUX_TIMEOUT_SEC);
        } catch (Exception e) {
            throw new IllegalStateException("Linux 性能探针执行失败: " + brief(e), e);
        }
        if (out == null || !out.contains("@@END")) {
            throw new IllegalStateException("Linux 性能探针未返回完整分区（目标机可能缺少 sh / procfs）"
                    + (out == null || out.isBlank() ? "" : "：" + firstLine(out)));
        }
        PerfSnapshotVO snap = LinuxPerfParser.parse(out, "remote-linux");
        if (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty()) {
            throw new IllegalStateException("Linux 性能探针返回空快照");
        }
        return snap;
    }

    /* ==================== 远程 Windows ==================== */

    /**
     * 远程 Windows：上传探针脚本并执行，解析输出 JSON。
     *
     * @param provider 通道
     * @param host     主机
     * @return 快照
     */
    private PerfSnapshotVO collectRemoteWindows(SystemInfoProvider provider, MsServerHost host) {
        String fileName = "ms-perf-" + scriptDigest + ".ps1";
        String winPath = WIN_TEMP_DIR + "\\" + fileName;
        String uploadPath = "C:/Windows/Temp/" + fileName;
        byte[] bytes = RemoteWinPerfProbe.SCRIPT.getBytes(StandardCharsets.UTF_8);
        Long hostId = host.getId();
        String key = hostId == null ? "" : hostId + ":" + scriptDigest;
        boolean firstAttempt = !uploaded.contains(key);
        try {
            return runRemoteWindows(provider, host, winPath, uploadPath, bytes, key);
        } catch (Exception first) {
            if (firstAttempt) {
                throw first instanceof IllegalStateException ise ? ise : new IllegalStateException(brief(first), first);
            }
            // 之前上传过但执行失败：可能是目标机临时目录被清理，重传一次再试
            uploaded.remove(key);
            try {
                return runRemoteWindows(provider, host, winPath, uploadPath, bytes, key);
            } catch (Exception second) {
                throw new IllegalStateException("Windows 性能探针执行失败: " + brief(second), second);
            }
        }
    }

    private PerfSnapshotVO runRemoteWindows(SystemInfoProvider provider, MsServerHost host, String winPath,
                                           String uploadPath, byte[] bytes, String key) {
        if (!uploaded.contains(key)) {
            boolean ok;
            try {
                ok = provider.uploadFile(host, uploadPath, new ByteArrayInputStream(bytes), bytes.length);
            } catch (Exception e) {
                throw new IllegalStateException("上传性能探针脚本失败（需目标机可写 " + WIN_TEMP_DIR + "）: " + brief(e), e);
            }
            if (!ok) {
                throw new IllegalStateException("上传性能探针脚本失败（需目标机可写 " + WIN_TEMP_DIR + "）");
            }
            uploaded.add(key);
        }
        String runPs = "& '" + winPath + "'";
        // Agent 通道的 exec 走目标机命令解释器（cmd 语义），显式包一层 PowerShell；SSH / WinRM 通道自行包装
        String cmd = provider instanceof AgentProvider ? PowerShellCommand.encoded(runPs) : runPs;
        String out = provider.exec(host, cmd, REMOTE_WIN_TIMEOUT_SEC);
        if (out == null || out.isBlank()) {
            throw new IllegalStateException("Windows 性能探针无输出");
        }
        if (out.contains("__MS_FAIL__")) {
            throw new IllegalStateException("Windows 性能探针执行失败: " + firstLine(out));
        }
        int start = out.indexOf('{');
        int end = out.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("Windows 性能探针输出无法解析: " + firstLine(out));
        }
        String json = out.substring(start, end + 1);
        try {
            PerfSnapshotVO snap = mapper.readValue(json, PerfSnapshotVO.class);
            if (snap == null || (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty())) {
                throw new IllegalStateException("Windows 性能探针返回空快照");
            }
            snap.setSource("remote-windows");
            return snap;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Windows 性能探针 JSON 解析失败: " + brief(e));
        }
    }

    /* ==================== 工具 ==================== */

    /**
     * POSIX 单引号转义。
     *
     * @param text 原文
     * @return 可安全拼进 sh 命令的片段（含外层单引号）
     */
    static String shQuote(String text) {
        String s = text == null ? "" : text;
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static String sha1Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (Exception e) {
            return "000000000000";
        }
    }

    private static String brief(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return msg.length() > 180 ? msg.substring(0, 180) + "…" : msg;
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "";
        }
        for (String line : text.split("\\r?\\n")) {
            if (!line.isBlank()) {
                String t = line.trim();
                return t.length() > 160 ? t.substring(0, 160) + "…" : t;
            }
        }
        return "";
    }
}
