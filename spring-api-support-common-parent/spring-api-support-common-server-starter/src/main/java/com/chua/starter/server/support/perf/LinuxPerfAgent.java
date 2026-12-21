package com.chua.starter.server.support.perf;

import com.chua.starter.server.support.model.PerfSnapshotVO;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 本机 Linux 性能扩展采集代理。
 *
 * <p>与 {@link WindowsPerfAgent} 同构：后台常驻线程按 {@code plugin.server.perf.interval-ms}
 * 周期执行 {@link LinuxPerfScript}（{@code sh -c}，内部含 0.5 秒两次采样求速率），把
 * {@link LinuxPerfParser} 解析出的 {@link PerfSnapshotVO} 缓存为最新快照；接口与 SSE 推送
 * 只读内存快照（毫秒级返回）。非 Linux 宿主机不启动线程，{@link #unavailableReason()} 给出原因。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
public class LinuxPerfAgent {

    /**
     * 单轮采集超时（毫秒）
     */
    private static final long COLLECT_TIMEOUT_MS = 15_000L;

    /**
     * 异常退出后的重试等待（毫秒）
     */
    private static final long RETRY_DELAY_MS = 2_000L;

    /**
     * 刷新间隔（毫秒）
     */
    private final long intervalMs;

    /**
     * 是否运行中
     */
    private volatile boolean running;

    /**
     * 当前采集子进程（供停服时销毁）
     */
    private volatile Process process;

    /**
     * 监督线程
     */
    private volatile Thread supervisor;

    /**
     * 最新快照
     */
    private final AtomicReference<PerfSnapshotVO> latest = new AtomicReference<>();

    /**
     * 最新快照接收时刻（毫秒）
     */
    private volatile long latestAt;

    /**
     * 不可用原因（可用时为 null）
     */
    private volatile String reason = "Linux 性能扩展采集尚未启动";

    public LinuxPerfAgent(@Value("${plugin.server.perf.interval-ms:2500}") long intervalMs) {
        this.intervalMs = Math.max(1000L, intervalMs);
    }

    /**
     * 启动监督线程（仅 Linux）。
     */
    @PostConstruct
    public void start() {
        if (!isLinux()) {
            reason = "Linux 性能扩展采集仅在 Linux 宿主机启用";
            return;
        }
        running = true;
        supervisor = new Thread(this::supervise, "linux-perf-agent");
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
     * @return 快照；尚未就绪或非 Linux 返回 null
     */
    public PerfSnapshotVO snapshot() {
        return latest.get();
    }

    /**
     * 取最新快照；尚未就绪时最多等待 {@code waitMs} 毫秒。
     *
     * @param waitMs 最长等待毫秒
     * @return 快照；超时或平台不支持返回 null
     */
    public PerfSnapshotVO snapshot(long waitMs) {
        long deadline = System.currentTimeMillis() + Math.max(0L, waitMs);
        while (latest.get() == null && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return latest.get();
    }

    /**
     * 最新快照是否可用。
     *
     * @return 已有快照返回 true
     */
    public boolean available() {
        return latest.get() != null;
    }

    /**
     * 最新快照接收时刻（毫秒）。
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
        return r == null ? "Linux 性能采集暂不可用" : r;
    }

    /**
     * 监督循环：周期执行探针脚本并刷新快照。
     */
    private void supervise() {
        while (running) {
            long started = System.currentTimeMillis();
            try {
                PerfSnapshotVO snap = collectLocal();
                latest.set(snap);
                latestAt = System.currentTimeMillis();
                reason = null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                if (latest.get() == null) {
                    reason = "Linux 性能采集不可用：" + brief(e);
                }
                log.debug("[linux-perf] 采集失败: {}", e.getMessage());
            }
            if (!running) {
                return;
            }
            long elapsed = System.currentTimeMillis() - started;
            long sleep = Math.max(RETRY_DELAY_MS, intervalMs - elapsed);
            try {
                Thread.sleep(sleep);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /**
     * 执行一轮本机 Linux 采集。
     *
     * @return 性能快照
     * @throws Exception 启动进程失败 / 超时 / 无输出
     */
    PerfSnapshotVO collectLocal() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("/bin/sh", "-c", LinuxPerfScript.SCRIPT);
        pb.redirectErrorStream(false);
        Process p = pb.start();
        process = p;
        Thread errDrain = new Thread(() -> drain(p.getErrorStream()), "linux-perf-agent-err");
        errDrain.setDaemon(true);
        errDrain.start();
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                out.append(line).append('\n');
            }
        }
        if (!p.waitFor(COLLECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            p.destroyForcibly();
            throw new IllegalStateException("探针脚本超时（" + COLLECT_TIMEOUT_MS + "ms）");
        }
        if (out.indexOf("@@END") < 0) {
            throw new IllegalStateException("探针脚本未输出完整分区（exit=" + p.exitValue() + "）");
        }
        PerfSnapshotVO snap = LinuxPerfParser.parse(out.toString(), "local-linux");
        if (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty()) {
            throw new IllegalStateException("探针脚本返回空快照");
        }
        return snap;
    }

    /**
     * 丢弃子进程 stderr，避免管道写满阻塞。
     *
     * @param in 错误流
     */
    private static void drain(InputStream in) {
        try (InputStream es = in) {
            es.transferTo(OutputStream.nullOutputStream());
        } catch (Exception ignored) {
            // 进程结束时管道关闭
        }
    }

    /**
     * 当前宿主是否 Linux。
     *
     * @return Linux 返回 true
     */
    private static boolean isLinux() {
        String os = System.getProperty("os.name", "").toLowerCase();
        return os.contains("linux");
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
