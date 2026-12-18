package com.chua.starter.server.support.perf;

import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 本机 Windows 性能扩展采集代理。
 *
 * <p><b>为什么常驻</b>：单次拉起 PowerShell + 加载 CIM 模块约 5.5 秒；而处理器 / 内存 / 物理磁盘 /
 * GPU 引擎这些性能计数器每轮只需要约 1.3 秒。因此本服务在后台维持一个常驻 PowerShell 进程
 * （{@code win-perf-agent.ps1}），逐周期向 stdout 输出一行 JSON，由 Java 侧读取并缓存为最新快照；
 * 接口与 SSE 推送只读内存里的最新快照（毫秒级返回），不在请求线程里起进程。</p>
 *
 * <p>口径：</p>
 * <ul>
 *   <li>仅 Windows 启用；其它平台 {@link #snapshot(long)} 返回 {@code null}，
 *       {@link #unavailableReason()} 给出原因；</li>
 *   <li>进程退出（脚本异常 / PowerShell 被清理）后 5 秒自动重启；</li>
 *   <li>脚本收录在类路径 {@code com/chua/starter/server/support/perf/win-perf-agent.ps1}，
 *       启动时释放到临时目录执行（文件名带内容摘要，脚本更新即换新文件）。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
public class WindowsPerfAgent {

    /**
     * 类路径下的采集脚本
     */
    private static final String SCRIPT_RESOURCE = "/com/chua/starter/server/support/perf/win-perf-agent.ps1";

    /**
     * 脚本释放目录（临时目录下）
     */
    private static final String WORK_DIR = "chua-perf-agent";

    /**
     * 进程异常退出后的重启等待（毫秒）
     */
    private static final long RESTART_DELAY_MS = 5_000L;

    /**
     * JSON 解析（忽略脚本新增的未知字段）
     */
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 动态计数器刷新间隔（毫秒，传给脚本）
     */
    private final long intervalMs;

    /**
     * 是否运行中（停止后监督线程不再重启子进程）
     */
    private volatile boolean running;

    /**
     * 当前子进程
     */
    private volatile Process process;

    /**
     * 监督线程
     */
    private volatile Thread supervisor;

    /**
     * 最新快照（脚本每周期覆盖）
     */
    private volatile PerfSnapshotVO latest;

    /**
     * 最新快照的接收时刻（毫秒）
     */
    private volatile long latestAt;

    /**
     * 不可用时的原因（可用时为 null）
     */
    private volatile String reason = "性能扩展采集尚未启动";

    public WindowsPerfAgent(@Value("${plugin.server.perf.interval-ms:2500}") long intervalMs) {
        this.intervalMs = Math.max(800L, intervalMs);
    }

    /**
     * 启动监督线程（仅 Windows）。
     */
    @PostConstruct
    public void start() {
        if (!isWindows()) {
            reason = "性能扩展采集仅支持本机 Windows 通道";
            return;
        }
        running = true;
        supervisor = new Thread(this::supervise, "win-perf-agent");
        supervisor.setDaemon(true);
        supervisor.start();
    }

    /**
     * 停服时结束子进程与监督线程。
     */
    @PreDestroy
    public void stop() {
        running = false;
        Process p = process;
        if (p != null) {
            try {
                p.destroy();
            } catch (Exception ignored) {
                // 停服阶段忽略销毁异常
            }
        }
        Thread t = supervisor;
        if (t != null) {
            t.interrupt();
        }
    }

    /**
     * 取最新快照（不等待）。
     *
     * @return 快照；尚未就绪或平台不支持时为 null
     */
    public PerfSnapshotVO snapshot() {
        return latest;
    }

    /**
     * 取最新快照；尚未就绪时最多等待 {@code waitMs} 毫秒（首次冷启动广脚本约 4–6 秒）。
     *
     * @param waitMs 最长等待毫秒
     * @return 快照；超时或平台不支持时为 null
     */
    public PerfSnapshotVO snapshot(long waitMs) {
        long deadline = System.currentTimeMillis() + Math.max(0L, waitMs);
        while (latest == null && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return latest;
    }

    /**
     * 最新快照是否可用。
     *
     * @return 已有快照返回 true
     */
    public boolean available() {
        return latest != null;
    }

    /**
     * 最新快照的接收时刻。
     *
     * @return 毫秒时间戳；尚无快照为 0
     */
    public long latestAt() {
        return latestAt;
    }

    /**
     * 不可用时的人类可读原因。
     *
     * @return 原因文本
     */
    public String unavailableReason() {
        String r = reason;
        return r == null ? "本机性能计数器采集暂不可用" : r;
    }

    /**
     * 监督循环：拉起脚本进程、读 JSON 行、退出后延时重启。
     */
    private void supervise() {
        while (running) {
            Path script = null;
            try {
                script = materializeScript();
                ProcessBuilder pb = new ProcessBuilder(
                        "powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                        "-ExecutionPolicy", "Bypass", "-File", script.toString(),
                        "-IntervalMs", String.valueOf(intervalMs));
                pb.redirectErrorStream(false);
                Process p = pb.start();
                process = p;
                Thread errDrain = new Thread(() -> drain(p.getErrorStream()), "win-perf-agent-err");
                errDrain.setDaemon(true);
                errDrain.start();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        PerfSnapshotVO snap = parseLine(line);
                        if (snap != null) {
                            latest = snap;
                            latestAt = System.currentTimeMillis();
                            reason = null;
                        }
                    }
                }
                p.waitFor();
                if (latest == null) {
                    reason = "本机性能计数器采集未输出数据（PowerShell 不可用或执行策略受限）";
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                if (latest == null) {
                    reason = "本机性能计数器采集启动失败：" + brief(e);
                }
                log.debug("[win-perf] 采集进程异常: {}", e.getMessage());
            }
            if (!running) {
                return;
            }
            try {
                Thread.sleep(RESTART_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /**
     * 丢弃子进程 stderr，避免管道写满导致脚本阻塞。
     *
     * @param in 错误流
     */
    private static void drain(InputStream in) {
        try (InputStream es = in) {
            es.transferTo(OutputStream.nullOutputStream());
        } catch (IOException ignored) {
            // 进程结束时管道关闭
        }
    }

    /**
     * 解析一行 JSON。
     *
     * @param raw 原始行
     * @return 快照；非 JSON / 带 error 字段的行返回 null
     */
    private PerfSnapshotVO parseLine(String raw) {
        if (raw == null) {
            return null;
        }
        String line = raw.replace("\uFEFF", "").trim();
        int start = line.indexOf('{');
        if (start < 0) {
            return null;
        }
        line = line.substring(start);
        try {
            PerfSnapshotVO snap = mapper.readValue(line, PerfSnapshotVO.class);
            if (snap == null) {
                return null;
            }
            boolean empty = snap.getCpu() == null && snap.getMemory() == null
                    && (snap.getDisks() == null || snap.getDisks().isEmpty())
                    && (snap.getGpus() == null || snap.getGpus().isEmpty());
            if (empty) {
                reason = "本机性能计数器采集返回空快照：" + line.substring(0, Math.min(120, line.length()));
                return null;
            }
            return snap;
        } catch (Exception e) {
            log.debug("[win-perf] 跳过无法解析的输出行: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 把类路径脚本释放到临时目录（文件名含内容摘要）。
     *
     * @return 脚本文件路径
     * @throws IOException 读取资源或写文件失败
     */
    private Path materializeScript() throws Exception {
        byte[] bytes;
        try (InputStream in = WindowsPerfAgent.class.getResourceAsStream(SCRIPT_RESOURCE)) {
            if (in == null) {
                throw new IOException("缺少采集脚本资源 " + SCRIPT_RESOURCE);
            }
            bytes = in.readAllBytes();
        }
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes)).substring(0, 12);
        Path dir = Paths.get(System.getProperty("java.io.tmpdir", "."), WORK_DIR);
        Files.createDirectories(dir);
        Path target = dir.resolve("win-perf-agent-" + digest + ".ps1");
        if (!Files.exists(target) || Files.size(target) != bytes.length) {
            Path tmp = dir.resolve("win-perf-agent-" + digest + ".ps1.tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    /**
     * 当前是否 Windows。
     *
     * @return Windows 返回 true
     */
    private static boolean isWindows() {
        String os = System.getProperty("os.name", "");
        return os.toLowerCase().contains("win");
    }

    /**
     * 异常简述。
     *
     * @param e 异常
     * @return 简述文本
     */
    private static String brief(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return msg.length() > 120 ? msg.substring(0, 120) + "…" : msg;
    }
}
