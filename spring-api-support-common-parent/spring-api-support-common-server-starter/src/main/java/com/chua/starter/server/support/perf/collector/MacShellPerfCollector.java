package com.chua.starter.server.support.perf.collector;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.MacPerfParser;
import com.chua.starter.server.support.perf.MacPerfScript;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.chua.starter.server.support.util.HostPlatforms;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * macOS 性能扩展采集器：执行 POSIX 探针脚本（{@link MacPerfScript}）并由 {@link MacPerfParser} 解析。
 *
 * <p>本机（原生 {@code perf.snapshot} 不可用时的回落）用 {@code sh -c} 直接执行；远程 macOS 主机
 * 经通道 {@code exec} 执行。两条路径使用同一份脚本与解析器。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Spi(value = "macos-shell", order = 200)
public class MacShellPerfCollector implements HostPerfCollector {

    /**
     * 本地 macOS 探针执行预算（秒）
     */
    private static final long LOCAL_TIMEOUT_SEC = 20L;

    /**
     * 远程 macOS 探针执行预算（秒）
     */
    private static final long REMOTE_TIMEOUT_SEC = 30L;

    @Override
    public String name() {
        return "macos-shell";
    }

    @Override
    public boolean supports(HostPerfContext ctx) {
        return ctx != null && HostPlatforms.MACOS.equals(ctx.platform())
                && (ctx.local() || ctx.provider() != null);
    }

    @Override
    public PerfSnapshotVO collect(HostPerfContext ctx) throws Exception {
        String out;
        if (ctx.local()) {
            out = runLocal();
        } else {
            String cmd = "sh -c " + PerfCollectSupport.shQuote(MacPerfScript.SCRIPT);
            try {
                out = ctx.provider().exec(ctx.host(), cmd, REMOTE_TIMEOUT_SEC);
            } catch (Exception e) {
                throw new IllegalStateException("macOS 性能探针执行失败: " + PerfCollectSupport.brief(e), e);
            }
        }
        if (out == null || !out.contains("@@END")) {
            throw new IllegalStateException("macOS 性能探针未返回完整分区（目标机可能缺少 sh / sysctl）"
                    + (out == null || out.isBlank() ? "" : "：" + PerfCollectSupport.firstLine(out)));
        }
        PerfSnapshotVO snap = MacPerfParser.parse(out, ctx.local() ? "local-macos" : "remote-macos");
        if (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty()) {
            throw new IllegalStateException("macOS 性能探针返回空快照");
        }
        return snap;
    }

    /**
     * 本机执行：{@code sh -c <script>}，带超时（超时强制销毁进程）。
     *
     * @return 探针 stdout
     * @throws Exception 执行失败或超时
     */
    private static String runLocal() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("sh", "-c", MacPerfScript.SCRIPT);
        Process p = pb.start();
        CompletableFuture<String> outFuture = CompletableFuture.supplyAsync(() -> {
            try {
                return new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        try {
            String out = outFuture.get(LOCAL_TIMEOUT_SEC, TimeUnit.SECONDS);
            p.waitFor(1, TimeUnit.SECONDS);
            return out;
        } catch (java.util.concurrent.TimeoutException e) {
            p.destroyForcibly();
            throw new IllegalStateException("macOS 性能探针执行超时（" + LOCAL_TIMEOUT_SEC + "s）");
        }
    }
}
