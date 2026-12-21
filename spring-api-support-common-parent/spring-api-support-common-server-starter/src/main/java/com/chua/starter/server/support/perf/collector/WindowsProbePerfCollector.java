package com.chua.starter.server.support.perf.collector;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.connection.PowerShellCommand;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.RemoteWinPerfProbe;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.chua.starter.server.support.spi.impl.AgentProvider;
import com.chua.starter.server.support.util.HostPlatforms;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 远程 Windows 性能扩展采集器：经通道上传并执行 {@link RemoteWinPerfProbe} 脚本，解析一行 JSON。
 *
 * <p>脚本按内容摘要命名（{@code ms-perf-<digest>.ps1}），每台主机只上传一次；执行失败时
 * 自动重传一次（目标机临时目录被清理的常见场景）。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Spi(value = "windows-probe", order = 200)
public class WindowsProbePerfCollector implements HostPerfCollector {

    /**
     * 远程 Windows 探针执行预算（秒）
     */
    private static final long REMOTE_WIN_TIMEOUT_SEC = 30L;

    /**
     * 远程 Windows 探针脚本暂存目录（与通道已有 execViaFile 同口径）
     */
    private static final String WIN_TEMP_DIR = "C:\\Windows\\Temp";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 已上传过探针脚本的主机（hostId:摘要）；跨实例共享，避免 ServiceProvider 每次新建实例后重复上传
     */
    private static final Set<String> UPLOADED = ConcurrentHashMap.newKeySet();

    private final String scriptDigest = PerfCollectSupport.shortDigest(
            RemoteWinPerfProbe.SCRIPT.getBytes(StandardCharsets.UTF_8));

    @Override
    public String name() {
        return "windows-probe";
    }

    @Override
    public boolean supports(HostPerfContext ctx) {
        return ctx != null && !ctx.local() && ctx.provider() != null
                && HostPlatforms.WINDOWS.equals(ctx.platform());
    }

    @Override
    public PerfSnapshotVO collect(HostPerfContext ctx) {
        String fileName = "ms-perf-" + scriptDigest + ".ps1";
        String winPath = WIN_TEMP_DIR + "\\" + fileName;
        String uploadPath = "C:/Windows/Temp/" + fileName;
        byte[] bytes = RemoteWinPerfProbe.SCRIPT.getBytes(StandardCharsets.UTF_8);
        Long hostId = ctx.host().getId();
        String key = hostId == null ? "" : hostId + ":" + scriptDigest;
        boolean firstAttempt = !UPLOADED.contains(key);
        try {
            return runRemoteWindows(ctx, winPath, uploadPath, bytes, key);
        } catch (Exception first) {
            if (firstAttempt) {
                throw first instanceof IllegalStateException ise ? ise
                        : new IllegalStateException(PerfCollectSupport.brief(first), first);
            }
            // 之前上传过但执行失败：可能是目标机临时目录被清理，重传一次再试
            UPLOADED.remove(key);
            try {
                return runRemoteWindows(ctx, winPath, uploadPath, bytes, key);
            } catch (Exception second) {
                throw new IllegalStateException("Windows 性能探针执行失败: " + PerfCollectSupport.brief(second), second);
            }
        }
    }

    private PerfSnapshotVO runRemoteWindows(HostPerfContext ctx, String winPath, String uploadPath,
                                            byte[] bytes, String key) {
        if (!UPLOADED.contains(key)) {
            boolean ok;
            try {
                ok = ctx.provider().uploadFile(ctx.host(), uploadPath, new ByteArrayInputStream(bytes), bytes.length);
            } catch (Exception e) {
                throw new IllegalStateException("上传性能探针脚本失败（需目标机可写 " + WIN_TEMP_DIR + "）: "
                        + PerfCollectSupport.brief(e), e);
            }
            if (!ok) {
                throw new IllegalStateException("上传性能探针脚本失败（需目标机可写 " + WIN_TEMP_DIR + "）");
            }
            UPLOADED.add(key);
        }
        String runPs = "& '" + winPath + "'";
        // Agent 通道的 exec 走目标机命令解释器（cmd 语义），显式包一层 PowerShell；SSH / WinRM 通道自行包装
        String cmd = ctx.provider() instanceof AgentProvider ? PowerShellCommand.encoded(runPs) : runPs;
        String out = ctx.provider().exec(ctx.host(), cmd, REMOTE_WIN_TIMEOUT_SEC);
        if (out == null || out.isBlank()) {
            throw new IllegalStateException("Windows 性能探针无输出");
        }
        if (out.contains("__MS_FAIL__")) {
            throw new IllegalStateException("Windows 性能探针执行失败: " + PerfCollectSupport.firstLine(out));
        }
        int start = out.indexOf('{');
        int end = out.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("Windows 性能探针输出无法解析: " + PerfCollectSupport.firstLine(out));
        }
        String json = out.substring(start, end + 1);
        try {
            PerfSnapshotVO snap = MAPPER.readValue(json, PerfSnapshotVO.class);
            if (snap == null || (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty())) {
                throw new IllegalStateException("Windows 性能探针返回空快照");
            }
            snap.setSource("remote-windows");
            return snap;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Windows 性能探针 JSON 解析失败: " + PerfCollectSupport.brief(e));
        }
    }
}
