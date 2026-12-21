package com.chua.starter.server.support.perf.collector;

import com.chua.common.support.nativeapi.NativeServices;
import com.chua.common.support.nativeapi.SysInformerSpi;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.perf.spi.HostPerfCollector;
import com.chua.starter.server.support.perf.spi.HostPerfContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 本机性能扩展采集器（原生动态库实现，Windows / Linux / macOS 三平台共用）。
 *
 * <p>调用 {@code utils-support-native-sysinformer} 的 {@code sysinformer_call("perf.snapshot", "{}")}，
 * 由 Rust cdylib 内的 {@code perf_windows.rs} / {@code perf_linux.rs} / {@code perf_macos.rs}
 * 分别采集；返回的 JSON 字段与 {@link PerfSnapshotVO} 同名（camelCase），直接反序列化。
 * 旧版本原生产物不含 {@code perf.snapshot} 时抛出可读异常，由门户回落到脚本采集器/常驻代理。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Spi(value = "native", order = 400)
public class NativePerfCollector implements HostPerfCollector {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Override
    public String name() {
        return "native";
    }

    @Override
    public boolean supports(HostPerfContext ctx) {
        return ctx != null && ctx.local() && NativeServices.get(SysInformerSpi.class) != null;
    }

    @Override
    public PerfSnapshotVO collect(HostPerfContext ctx) throws Exception {
        SysInformerSpi spi = NativeServices.get(SysInformerSpi.class);
        if (spi == null) {
            throw new IllegalStateException("原生动态库未加载（SysInformerSpi 不可用）");
        }
        String raw = spi.call("perf.snapshot", "{}");
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException("原生 perf.snapshot 无返回");
        }
        JsonNode env = MAPPER.readTree(raw);
        if (!env.path("ok").asBoolean(false)) {
            throw new IllegalStateException("原生 perf.snapshot 不支持或失败: " + env.path("error").asText("未知原因"));
        }
        JsonNode data = env.get("data");
        if (data == null || data.isNull() || !data.isObject()) {
            throw new IllegalStateException("原生 perf.snapshot 未返回快照对象");
        }
        PerfSnapshotVO snap = MAPPER.treeToValue(data, PerfSnapshotVO.class);
        String platform = ctx.platform() == null ? "" : ctx.platform().toLowerCase(Locale.ROOT);
        snap.setSource("local-" + platform);
        snap.setCollectedAt(LocalDateTime.now().withNano(0).toString());
        if (snap.getCpu() == null && snap.getMemory() == null && snap.getDisks().isEmpty()) {
            throw new IllegalStateException("原生 perf.snapshot 返回空快照");
        }
        return snap;
    }
}
