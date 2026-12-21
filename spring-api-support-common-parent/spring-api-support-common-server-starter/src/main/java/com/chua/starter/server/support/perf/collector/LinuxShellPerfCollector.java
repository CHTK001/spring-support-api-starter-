package com.chua.starter.server.support.perf.collector;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.LinuxPerfParser;
import com.chua.starter.server.support.perf.LinuxPerfScript;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.chua.starter.server.support.util.HostPlatforms;

/**
 * 远程 Linux 性能扩展采集器：经通道 {@code exec} 执行 POSIX 探针脚本
 * （{@link LinuxPerfScript}），由 {@link LinuxPerfParser} 解析（与本机 Linux 同一份解析器）。
 *
 * @author CH
 * @since 4.0.0.52
 */
@Spi(value = "linux-shell", order = 200)
public class LinuxShellPerfCollector implements HostPerfCollector {

    /**
     * 远程 Linux 探针执行预算（秒）
     */
    private static final long REMOTE_LINUX_TIMEOUT_SEC = 25L;

    @Override
    public String name() {
        return "linux-shell";
    }

    @Override
    public boolean supports(HostPerfContext ctx) {
        return ctx != null && !ctx.local() && ctx.provider() != null
                && HostPlatforms.LINUX.equals(ctx.platform());
    }

    @Override
    public PerfSnapshotVO collect(HostPerfContext ctx) {
        String cmd = "sh -c " + PerfCollectSupport.shQuote(LinuxPerfScript.SCRIPT);
        String out;
        try {
            out = ctx.provider().exec(ctx.host(), cmd, REMOTE_LINUX_TIMEOUT_SEC);
        } catch (Exception e) {
            throw new IllegalStateException("Linux 性能探针执行失败: " + PerfCollectSupport.brief(e), e);
        }
        if (out == null || !out.contains("@@END")) {
            throw new IllegalStateException("Linux 性能探针未返回完整分区（目标机可能缺少 sh / procfs）"
                    + (out == null || out.isBlank() ? "" : "：" + PerfCollectSupport.firstLine(out)));
        }
        PerfSnapshotVO snap = LinuxPerfParser.parse(out, "remote-linux");
        if (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty()) {
            throw new IllegalStateException("Linux 性能探针返回空快照");
        }
        return snap;
    }
}
