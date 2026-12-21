package com.chua.starter.server.support.perf.spi;

import com.chua.starter.server.support.model.PerfSnapshotVO;

/**
 * 主机性能扩展快照（perf）采集器 SPI。
 *
 * <p>门户 {@code HostPerfService} 是唯一消费方：按 {@code @Spi(order)} 从高到低遍历实现，
 * 取第一个 {@link #supports(HostPerfContext)} 为真且采集成功的实现；任一实现不可用/失败时
 * 自动尝试下一个，不让单条通道故障拖垮性能页。</p>
 *
 * <p>实现登记在 {@code META-INF/extensions/com.chua.starter.server.support.perf.spi.HostPerfCollector}，
 * 当前四个实现：</p>
 * <ul>
 *   <li>{@code native}（order 400）：本机 Windows / Linux / macOS 走原生动态库
 *       {@code SysInformerSpi.call("perf.snapshot", "{}")}（Rust cdylib，三平台同一套实现）；</li>
 *   <li>{@code windows-probe}（order 200）：远程 Windows，经通道上传并执行 PowerShell 探针；</li>
 *   <li>{@code linux-shell}（order 200）：远程 Linux，经通道执行 POSIX 探针脚本并由 Java 解析；</li>
 *   <li>{@code macos-shell}（order 200）：macOS（本机回落 / 远程），执行 POSIX 探针脚本并由 Java 解析。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.52
 */
public interface HostPerfCollector {

    /**
     * 采集器名（与 SPI 别名一致：native / windows-probe / linux-shell / macos-shell）。
     *
     * @return 名称
     */
    String name();

    /**
     * 是否支持该上下文。实现只做轻量判断（平台/方向/可用性），不发起远端调用。
     *
     * @param ctx 上下文
     * @return 支持返回 true
     */
    boolean supports(HostPerfContext ctx);

    /**
     * 执行一次采集。
     *
     * @param ctx 上下文
     * @return 性能扩展快照（source 已按 local-windows / remote-linux 等口径填好）
     * @throws Exception 采集失败（门户会继续尝试下一个采集器并记录原因）
     */
    PerfSnapshotVO collect(HostPerfContext ctx) throws Exception;
}
