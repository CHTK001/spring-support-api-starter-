package com.chua.starter.server.support.perf.spi;

import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.spi.SystemInfoProvider;

/**
 * 性能扩展快照（perf）采集上下文。
 *
 * <p>门户 {@code HostPerfService} 把「本机 / 远程 + 平台」归一成上下文，交由
 * {@link HostPerfCollector} SPI 按优先级选取能处理的采集器。</p>
 *
 * @param host     远程目标主机；本机采集时为 {@code null}
 * @param provider 远程采集通道；本机采集时为 {@code null}
 * @param platform 平台标识（{@code HostPlatforms} 的 WINDOWS / LINUX / MACOS）
 * @param local    是否本机采集
 * @author CH
 * @since 4.0.0.52
 */
public record HostPerfContext(MsServerHost host, SystemInfoProvider provider, String platform, boolean local) {

    /**
     * 构造本机采集上下文。
     *
     * @param platform 平台标识（WINDOWS / LINUX / MACOS）
     * @return 上下文
     */
    public static HostPerfContext local(String platform) {
        return new HostPerfContext(null, null, platform, true);
    }

    /**
     * 构造远程采集上下文。
     *
     * @param host     目标主机
     * @param provider 采集通道
     * @param platform 平台标识（WINDOWS / LINUX / MACOS）
     * @return 上下文
     */
    public static HostPerfContext remote(MsServerHost host, SystemInfoProvider provider, String platform) {
        return new HostPerfContext(host, provider, platform, false);
    }
}
