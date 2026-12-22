package com.chua.starter.server.support.service.impl;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.model.DeletedFilesVO;
import com.chua.starter.server.support.model.DiskRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.FirewallRuleRowVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.HostInfoVO;
import com.chua.starter.server.support.model.HostMetricsVO;
import com.chua.starter.server.support.model.HostProfileVO;
import com.chua.starter.server.support.model.HostResourceSummaryVO;
import com.chua.starter.server.support.model.InodeUsageVO;
import com.chua.starter.server.support.model.MountRowVO;
import com.chua.starter.server.support.model.NetProcessRowVO;
import com.chua.starter.server.support.model.NetworkInterfaceRowVO;
import com.chua.starter.server.support.model.PerfSnapshotVO;
import com.chua.starter.server.support.model.ProcessRowVO;
import com.chua.starter.server.support.model.ProcessSummaryVO;
import com.chua.starter.server.support.model.SectionPage;
import com.chua.starter.server.support.model.ServiceRowVO;
import com.chua.starter.server.support.model.StartupItemVO;
import com.chua.starter.server.support.model.SystemConfigItemVO;
import com.chua.starter.server.support.service.AgentHttpClient;
import com.chua.starter.server.support.service.HostHistoryService;
import com.chua.starter.server.support.service.HostProfileService;
import com.chua.starter.server.support.spi.SectionUnavailableException;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.spi.SystemInfoProviderRouter;
import com.chua.starter.server.support.spi.impl.AgentProvider;
import com.chua.starter.server.support.spi.impl.LocalOshiProvider;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.service.PushConfigService;
import com.chua.starter.server.support.service.ServerHostService;
import com.chua.starter.server.support.util.HostPlatforms;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 主机画像服务实现：所有分区数据经 {@link SystemInfoProvider} 通道取得。
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HostProfileServiceImpl implements HostProfileService {

    /**
     * Agent 接入的主机台账值：仅该通道回写 Agent 安装状态与端口
     */
    private static final String CHANNEL_AGENT = "AGENT";

    /**
     * 推送配置
     */
    private final PushConfigService pushConfigService;

    /**
     * 进程/服务分区的默认抓取条数
     */
    private static final int DEFAULT_SECTION_SIZE = 50;

    /**
     * 进程/服务分区单次允许的最大条数
     */
    private static final int MAX_SECTION_SIZE = 500;

    private static final DateTimeFormatter PROCESS_START_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 关键字检索时向通道取的宽页条数：候选集截断只会少命中，不影响无关键字时的通道分页
     */
    private static final int KEYWORD_SCAN_LIMIT = 2000;

    /**
     * 主机历史清理的最小触发间隔（1 小时）。清理挂在采集成功后的低频分支，
     * 不自起调度，避免与既有采集重复。
     */
    private static final long HISTORY_PRUNE_INTERVAL_MS = 3_600_000L;

    /**
     * 主机台账服务
     */
    private final ServerHostService serverHostService;

    /**
     * agent HTTP 客户端（仅用于取 Agent 端口）
     */
    private final AgentHttpClient agentClient;

    /**
     * 采集通道路由器
     */
    private final SystemInfoProviderRouter providerRouter;

    /**
     * JSON 序列化（网卡列表落库）
     */
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    /**
     * 主机画像长期历史服务。历史是附属能力，用 ObjectProvider 取用：
     * 未装配（如裁剪宿主）时直接跳过，不阻断采集主流程。
     */
    private final ObjectProvider<HostHistoryService> hostHistoryProvider;

    /**
     * 上次主机历史清理时刻（毫秒）。用时间戳节流，避免每轮采集都跑 prune；
     * 初值取构造时刻，使服务启动后第一小时内不触发清理。
     */
    private final java.util.concurrent.atomic.AtomicLong historyLastPruneAt =
            new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());

    /**
     * 性能扩展快照服务（跨平台跨通道：本机 Windows/Linux 常驻快照 + 远程 Windows/Linux 探针）
     */
    private final com.chua.starter.server.support.perf.HostPerfService hostPerfService;

    @Override
    public ReturnResult<HostProfileVO> refresh(Long hostId, boolean persist) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        SystemInfoProvider provider;
        HostInfoVO info;
        try {
            provider = providerRouter.route(host);
            info = provider.hostInfo(host);
        } catch (Exception e) {
            String reason = cut(e.getMessage());
            if (persist) {
                markError(hostId, reason);
            }
            return ReturnResult.error("通道不可达: " + reason);
        }
        if (info == null) {
            if (persist) {
                markError(hostId, "通道返回空的基础信息");
            }
            return ReturnResult.error("通道未返回主机基础信息");
        }
        HostMetricsVO metrics;
        try {
            metrics = metrics(provider, host, info);
        } catch (Exception e) {
            String reason = cut(e.getMessage());
            if (persist) {
                markError(hostId, reason);
            }
            return ReturnResult.error("指标采集失败: " + reason);
        }

        HostProfileVO vo = new HostProfileVO(
                info,
                metrics,
                host,
                isAgentProvider(provider) ? agentClient.portOf(host) : 0,
                osMismatch(host, info),
                LocalDateTime.now().toString());
        if (persist) {
            persistSnapshot(host, info, metrics, provider);
        } else {
            clearError(hostId);
        }
        // 历史落库是附属能力：采集成功、指标有真实值时才记录；失败/空快照不写，且绝不影响主流程
        recordHistory(host.getId(), metrics);
        return ReturnResult.ok(vo);
    }

    @Override
    public ReturnResult<HostProfileVO> snapshot(Long hostId) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        return ReturnResult.ok(fromStored(host));
    }

    @Override
    public ReturnResult<HostResourceSummaryVO> summary(Long hostId) {
        return collect(hostId, (provider, host) -> {
            InodeUsageVO inode = provider.inodeUsage(host);
            // 进程 / 线程数要拉整张进程表，状态条不用这两个值，这里给 -1（前端显示「—」）
            return new HostResourceSummaryVO(
                    handleCount(provider, host),
                    -1,
                    -1,
                    inode.used(),
                    inode.total(),
                    inode.percent(),
                    inode.mount(),
                    LocalDateTime.now().toString());
        });
    }

    @Override
    public ReturnResult<PerfSnapshotVO> perf(Long hostId) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        SystemInfoProvider provider;
        try {
            provider = providerRouter.route(host);
        } catch (Exception e) {
            return ReturnResult.error("通道不可达: " + cut(e.getMessage()));
        }
        // 跨平台跨通道：本机 Windows/Linux 读常驻快照；远程 Linux/Windows 经通道探针采集（带短 TTL 缓存）
        return hostPerfService.snapshot(host, provider);
    }

    /**
     * 由台账行还原画像视图（不触发任何通道采集）。
     *
     * @param h 台账主机行
     * @return 表中保存的画像视图，从未采集过的字段为空 / 0
     */
    private HostProfileVO fromStored(MsServerHost h) {
        double memTotal = h.getServerHostMemoryMb() == null ? 0.0 : h.getServerHostMemoryMb();
        double memPct = h.getServerHostMemUsage() == null ? 0.0 : h.getServerHostMemUsage();
        double diskTotal = h.getServerHostDiskGb() == null ? 0.0 : h.getServerHostDiskGb();
        double diskPct = h.getServerHostDiskUsage() == null ? 0.0 : h.getServerHostDiskUsage();
        long memUsed = Math.round(memTotal * memPct / 100.0);
        double diskUsed = round(diskTotal * diskPct / 100.0);

        HostInfoVO info = new HostInfoVO();
        info.setHostname(h.getServerHostOsHostname());
        info.setOs(h.getServerHostOsType());
        info.setOsName(h.getServerHostOsType());
        info.setOsVersion(h.getServerHostOsVersion());
        info.setArch(h.getServerHostOsArch());
        info.setCpuCores(h.getServerHostCpuCores());
        info.setMemoryMb((long) memTotal);
        info.setMemoryTotalMb((long) memTotal);
        info.setMemoryUsedMb(memUsed);
        info.setMemoryUsage(round(memPct));
        info.setCpuPercent(h.getServerHostCpuUsage() == null ? 0.0 : round(h.getServerHostCpuUsage()));
        info.setDiskTotalGb(diskTotal);
        info.setDiskUsedGb(diskUsed);
        info.setDiskReadKbs(h.getServerHostDiskReadKbs());
        info.setDiskWriteKbs(h.getServerHostDiskWriteKbs());
        info.setNetworkRxKb(h.getServerHostNetRxKbs());
        info.setNetworkTxKb(h.getServerHostNetTxKbs());
        info.setPublicIp(h.getServerHostPublicIp());
        info.setPrivateIp(h.getServerHostPrivateIp());
        info.setMac(h.getServerHostMac());
        info.setHostCode(h.getServerHostCode());
        info.setJavaVersion(h.getServerHostJavaVersion());
        info.setUptimeSec(h.getServerHostUptimeSec());
        info.setAgentVersion(h.getServerHostAgentVersion());
        info.setNetworkInterfaces(parseStoredNetworks(h.getServerHostNetworks()));

        HostMetricsVO metrics = new HostMetricsVO();
        metrics.setCpuPercent(info.getCpuPercent());
        metrics.setMemoryTotalMb((long) memTotal);
        metrics.setMemoryUsedMb(memUsed);
        metrics.setMemoryPercent(round(memPct));
        metrics.setDiskTotalGb(diskTotal);
        metrics.setDiskUsedGb(diskUsed);
        metrics.setDiskPercent(round(diskPct));
        metrics.setDiskReadKbs(h.getServerHostDiskReadKbs() == null ? 0.0 : round(h.getServerHostDiskReadKbs()));
        metrics.setDiskWriteKbs(h.getServerHostDiskWriteKbs() == null ? 0.0 : round(h.getServerHostDiskWriteKbs()));
        metrics.setNetworkRxKb(h.getServerHostNetRxKbs() == null ? 0.0 : round(h.getServerHostNetRxKbs()));
        metrics.setNetworkTxKb(h.getServerHostNetTxKbs() == null ? 0.0 : round(h.getServerHostNetTxKbs()));
        metrics.setUptimeSec(h.getServerHostUptimeSec() == null ? 0L : h.getServerHostUptimeSec());
        metrics.setCollectTime(h.getServerHostLastCollectTime() == null ? null
                : h.getServerHostLastCollectTime().toString());
        if (info.getCachedBytes() != null) {
            metrics.setCachedBytes(info.getCachedBytes());
        }
        if (info.getPagefileTotalMb() != null) {
            metrics.setPagefileTotalMb(info.getPagefileTotalMb());
        }
        // 采集产物列（进程/线程/句柄/缓存/分页/GPU/主频/温度）：快照读取时回填，
        // 否则只有 live=true 的实时画像才带这些值，服务/启动/连接页底栏恒为空
        if (h.getServerHostProcessCount() != null && h.getServerHostProcessCount() > 0) {
            info.setProcessCount(h.getServerHostProcessCount());
            metrics.setProcessCount(h.getServerHostProcessCount());
        }
        if (h.getServerHostThreadCount() != null && h.getServerHostThreadCount() > 0) {
            info.setThreadCount(h.getServerHostThreadCount());
            metrics.setThreadCount(h.getServerHostThreadCount());
        }
        if (h.getServerHostHandleCount() != null && h.getServerHostHandleCount() > 0) {
            info.setHandleCount(h.getServerHostHandleCount());
            metrics.setHandleCount(h.getServerHostHandleCount());
        }
        if (h.getServerHostCachedBytes() != null && h.getServerHostCachedBytes() > 0) {
            info.setCachedBytes(h.getServerHostCachedBytes());
            metrics.setCachedBytes(h.getServerHostCachedBytes());
        }
        if (h.getServerHostPagefileUsedMb() != null && h.getServerHostPagefileUsedMb() > 0) {
            info.setPagefileUsedMb(h.getServerHostPagefileUsedMb());
        }
        if (h.getServerHostPagefileTotalMb() != null && h.getServerHostPagefileTotalMb() > 0) {
            info.setPagefileTotalMb(h.getServerHostPagefileTotalMb());
            metrics.setPagefileTotalMb(h.getServerHostPagefileTotalMb());
        }
        if (h.getServerHostGpuPercent() != null) {
            info.setGpuPercent(h.getServerHostGpuPercent());
        }
        if (h.getServerHostCpuFreqMhz() != null && h.getServerHostCpuFreqMhz() > 0) {
            info.setCpuFreqMhz(h.getServerHostCpuFreqMhz());
        }
        if (h.getServerHostCpuTempC() != null) {
            info.setCpuTempC(h.getServerHostCpuTempC());
        }
        if (h.getServerHostCpuName() != null) {
            info.setCpuName(h.getServerHostCpuName());
        }
        if (h.getServerHostGpuModel() != null) {
            info.setGpu(h.getServerHostGpuModel());
        }

        HostProfileVO vo = new HostProfileVO(
                info,
                metrics,
                h,
                h.getServerHostAgentPort(),
                null,
                h.getServerHostLastCollectTime() == null ? null
                        : h.getServerHostLastCollectTime().toString());
        return vo;
    }

    /**
     * 解析台账里保存的网卡 JSON，失败 / 为空返回空列表。
     *
     * @param json 网卡列表 JSON
     * @return 网卡行列表
     */
    private List<NetworkInterfaceRowVO> parseStoredNetworks(String json) {
        if (json == null || json.isBlank()) {
            return java.util.Collections.emptyList();
        }
        try {
            List<NetworkInterfaceRowVO> list = objectMapper.readValue(json, objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, NetworkInterfaceRowVO.class));
            return list == null ? java.util.Collections.emptyList() : list;
        } catch (Exception e) {
            return java.util.Collections.emptyList();
        }
    }

    @Override
    public ReturnResult<SectionPage<NetProcessRowVO>> ports(Long hostId, Integer page, Integer size, String keyword) {
        int no = pageOf(page);
        int limit = sizeOf(size);
        String needle = lower(keyword);
        return collect(hostId, (provider, host) -> {
            List<NetProcessRowVO> filtered = provider.netProcesses(host).stream()
                    .filter(row -> {
                        String state = String.valueOf(row.state()).toUpperCase(Locale.ROOT);
                        return "LISTEN".equals(state) || "UNCONN".equals(state);
                    })
                    .filter(row -> needle.isEmpty() || matches(needle,
                            String.valueOf(row.localPort()), row.local(), row.process(),
                            row.protocol(), row.state()))
                    .toList();
            return slicePage(filtered, no, limit);
        });
    }

    @Override
    public ReturnResult<SectionPage<FirewallRuleRowVO>> firewall(Long hostId, Integer page, Integer size, String keyword) {
        int no = pageOf(page);
        int limit = sizeOf(size);
        String needle = lower(keyword);
        return collect(hostId, (provider, host) -> {
            List<FirewallRuleRowVO> filtered = provider.firewallRules(host).stream()
                    .filter(row -> needle.isEmpty() || matches(needle,
                            row.name(), row.chain(), row.direction(), row.action(),
                            row.profile(), row.protocol(), String.valueOf(row.localPort()),
                            row.target(), row.source(), row.destination()))
                    .toList();
            return slicePage(filtered, no, limit);
        });
    }

    @Override
    public ReturnResult<SectionPage<ProcessRowVO>> processes(Long hostId, Integer page, Integer size, String keyword) {
        int no = pageOf(page);
        int limit = sizeOf(size);
        String needle = lower(keyword);
        if (needle.isEmpty()) {
            return collect(hostId, (provider, host) -> slicePage(provider.processes(host, no, limit), no, limit));
        }
        return collect(hostId, (provider, host) -> slicePage(
                provider.processes(host, 1, KEYWORD_SCAN_LIMIT).stream()
                        .filter(row -> matches(needle, String.valueOf(row.pid()), row.name(), row.user(),
                                row.command(), row.path()))
                        .toList(), no, limit));
    }

    @Override
    public ReturnResult<SectionPage<ServiceRowVO>> services(Long hostId, Integer page, Integer size, String keyword) {
        int no = pageOf(page);
        int limit = sizeOf(size);
        String needle = lower(keyword);
        if (needle.isEmpty()) {
            return collect(hostId, (provider, host) -> slicePage(provider.services(host, no, limit), no, limit));
        }
        return collect(hostId, (provider, host) -> slicePage(
                provider.services(host, 1, KEYWORD_SCAN_LIMIT).stream()
                        .filter(row -> matches(needle, row.name(), row.displayName(), row.state(),
                                row.startType(), String.valueOf(row.pid())))
                        .toList(), no, limit));
    }

    @Override
    public ReturnResult<List<DiskRowVO>> disks(Long hostId) {
        return collect(hostId, (provider, host) -> provider.disks(host));
    }

    @Override
    public ReturnResult<List<NetworkInterfaceRowVO>> network(Long hostId) {
        return collect(hostId, (provider, host) -> provider.networkInterfaces(host));
    }

    @Override
    public ReturnResult<List<EnvVarVO>> env(Long hostId) {
        return collect(hostId, (provider, host) -> provider.env(host));
    }

    @Override
    public ReturnResult<List<MountRowVO>> mounts(Long hostId) {
        return collect(hostId, (provider, host) -> provider.mounts(host));
    }

    @Override
    public ReturnResult<String> mount(Long hostId, String source, String target, String fsType) {
        return act(hostId, (provider, host) -> provider.mount(host, source, target, fsType));
    }

    @Override
    public ReturnResult<String> unmount(Long hostId, String target) {
        return act(hostId, (provider, host) -> provider.unmount(host, target));
    }

    @Override
    public ReturnResult<List<SystemConfigItemVO>> systemConfigs(Long hostId) {
        ReturnResult<List<SystemConfigItemVO>> result = collect(hostId, (provider, host) -> provider.systemConfigs(host));
        if (!result.isOk()) {
            return result;
        }
        List<SystemConfigItemVO> rows = new java.util.ArrayList<>(
                result.getData() == null ? List.of() : result.getData());
        for (String section : PushConfigService.SECTIONS) {
            boolean enabled = pushConfigService.enabled(hostId, section);
            long intervalMs = pushConfigService.intervalMs(hostId, section);
            String label = pushConfigService.labelOf(section);
            rows.add(new SystemConfigItemVO("push." + section + ".enabled", label + "实时推送",
                    enabled ? "1" : "0", "", "本机", "ms_server_push_config",
                    true, true, false, "关闭后该分区不再推送；开启后按间隔采集",
                    "实时推送", "bool", "0=关闭;1=开启"));
            rows.add(new SystemConfigItemVO("push." + section + ".interval", label + "推送间隔",
                    PushConfigService.formatIntervalSeconds(intervalMs), "秒", "本机", "ms_server_push_config",
                    true, true, false, "最小 3 秒；改动下一轮生效",
                    "实时推送", "int", ""));
        }
        return ReturnResult.ok(rows);
    }

    @Override
    public ReturnResult<String> applySystemConfig(Long hostId, String key, String value) {
        if (key != null && key.startsWith("push.")) {
            String[] parts = key.split("\\.");
            if (parts.length == 3 && pushConfigService.isSupportedSection(parts[1])) {
                String section = parts[1];
                // 基线必须取「本分区」现行的开关与间隔：此前固定读 summary 再写回目标分区，
                // 改进程推送间隔时会拿资源摘要的值覆盖进程那一行（开关与间隔一起被串改）。
                boolean enabled = pushConfigService.enabled(hostId, section);
                long interval = pushConfigService.intervalMs(hostId, section);
                if ("enabled".equals(parts[2])) {
                    enabled = "1".equals(value) || "true".equalsIgnoreCase(value);
                } else if ("interval".equals(parts[2])) {
                    try {
                        interval = Math.max(PushConfigService.MIN_INTERVAL_MS,
                                Math.round(Double.parseDouble(value.trim()) * 1000D));
                    } catch (NumberFormatException e) {
                        return ReturnResult.error("间隔必须是数字（秒）: " + value);
                    }
                } else {
                    return ReturnResult.error("未知推送配置项: " + key);
                }
                pushConfigService.save(hostId, section, enabled, interval);
                return ReturnResult.ok("已保存，下一轮生效");
            }
            return ReturnResult.error("未知推送配置项: " + key);
        }
        return act(hostId, (provider, host) -> provider.applySystemConfig(host, key, value));
    }

    @Override
    public ReturnResult<DeletedFilesVO> deletedFiles(Long hostId) {
        return collect(hostId, (provider, host) -> provider.deletedFiles(host));
    }

    @Override
    public ReturnResult<String> releaseDeletedFile(Long hostId, long pid, int fd) {
        return act(hostId, (provider, host) -> provider.releaseDeletedFile(host, pid, fd));
    }

    @Override
    public ReturnResult<List<StartupItemVO>> startupItems(Long hostId) {
        // 通道不支持时 startupItems 返回 null：用 collectDeep 才能把「不支持」与「确实没有启动项」分开
        return collectDeep(hostId, "启动项", (provider, host) -> provider.startupItems(host));
    }

    /**
     * 统一执行一次主机写操作：动作结果由通道回查给出，服务层只转成对外响应。
     *
     * @param hostId 主机标识
     * @param writer 写操作
     * @return 成功时为结果说明，失败时为原因
     */
    private ReturnResult<String> act(Long hostId, BiFunction<SystemInfoProvider, MsServerHost, HostActionVO> writer) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        try {
            HostActionVO result = writer.apply(providerRouter.route(host), host);
            clearError(hostId);
            return result.success() ? ReturnResult.ok(result.message()) : ReturnResult.error(result.message());
        } catch (Exception e) {
            String reason = cut(e.getMessage());
            markError(hostId, reason);
            return ReturnResult.error("通道不可达: " + reason);
        }
    }

    /**
     * 统一执行一次分区采集：失败原因写回台账，成功清除历史失败。
     *
     * @param hostId 主机标识
     * @param reader 采集动作
     * @param <R>    返回类型
     * @return 分区数据
     */
    private <R> ReturnResult<R> collect(Long hostId, BiFunction<SystemInfoProvider, MsServerHost, R> reader) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        try {
            R rows = reader.apply(providerRouter.route(host), host);
            clearError(hostId);
            return ReturnResult.ok(rows);
        } catch (SectionUnavailableException e) {
            // 通道是通的，只是这个分区读不到（例如 iptables 要 root）。
            // 消息本身已经是动作建议，再套「通道不可达」会把排查带到网络上去。
            String reason = cut(e.getMessage());
            markError(hostId, reason);
            return ReturnResult.error(reason);
        } catch (Exception e) {
            String reason = cut(e.getMessage());
            markError(hostId, reason);
            return ReturnResult.error("通道不可达: " + reason);
        }
    }

    /**
     * 深度能力（System Informer 口径）专用采集：只有「通道不支持」才报错。
     *
     * <p><b>判定口径</b>：{@link SystemInfoProvider} 的深度方法默认返回 {@code null}，
     * 表示「本通道没有实现这项能力」（SSH / WinRM / HTTP / Prometheus 就是这样）；
     * 返回空集合表示「实现了，这次查到了 0 条」—— 例如服务器没有独立显卡、
     * 没有 WMI 热区，或用户输入的关键字匹配不到任何句柄。这两件事必须分开：
     * 前者要前端提示「该主机客户端未提供深度能力」，后者要正常显示「没有匹配结果」。</p>
     *
     * @param hostId     主机标识
     * @param capability 能力名（用于错误文案，如「进程句柄」）
     * @param reader     采集动作；返回 {@code null} 表示通道不支持该能力
     * @param <R>        返回类型
     * @return 有数据或合法空结果时成功；通道不支持时失败并说明原因
     */
    private <R> ReturnResult<R> collectDeep(Long hostId, String capability,
                                           BiFunction<SystemInfoProvider, MsServerHost, R> reader) {
        MsServerHost host = serverHostService.findById(hostId);
        if (host == null) {
            return ReturnResult.error("主机不存在: " + hostId);
        }
        SystemInfoProvider provider;
        try {
            provider = providerRouter.route(host);
        } catch (Exception e) {
            return ReturnResult.error("通道不可达: " + cut(e.getMessage()));
        }
        R rows;
        try {
            rows = reader.apply(provider, host);
        } catch (SectionUnavailableException e) {
            String reason = cut(e.getMessage());
            markError(hostId, reason);
            return ReturnResult.error(reason);
        } catch (Exception e) {
            String reason = cut(e.getMessage());
            markError(hostId, reason);
            return ReturnResult.error("通道不可达: " + reason);
        }
        // 只有 null 代表「通道未实现该能力」；空集合是合法的空结果，照常返回
        if (rows == null) {
            String channel = provider.getClass().getSimpleName();
            String reason = capability + "需要目标主机具备命令执行能力（本机 / SSH / WinRM / 监控客户端），"
                    + "且该平台方法集已实现；当前通道（" + channel + "）未提供该能力";
            return ReturnResult.error(reason);
        }
        clearError(hostId);
        return ReturnResult.ok(rows);
    }

    /**
     * 归一化页码，非法值按第一页处理。
     *
     * @param page 页码，可为 null
     * @return 从 1 开始的页码
     */
    private static int pageOf(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    /**
     * 归一化每页条数，避免无上限抓取打爆通道。
     *
     * @param size 每页条数，可为 null
     * @return 生效条数
     */
    private static int sizeOf(Integer size) {
        return size == null || size < 1 ? DEFAULT_SECTION_SIZE : Math.min(size, MAX_SECTION_SIZE);
    }

    /**
     * 关键字归一化：两端空白去掉并转小写，空串表示不过滤。
     *
     * @param keyword 原始关键字，可为 null
     * @return 可直接比对的关键字
     */
    private static String lower(String keyword) {
        return keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 任一展示字段命中关键字即保留（忽略大小写）。
     *
     * @param needle 已归一化的关键字
     * @param fields 参与匹配的字段，可为 null
     * @return 是否命中
     */
    private static boolean matches(String needle, String... fields) {
        for (String field : fields) {
            if (field != null && field.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 对内存候选集按请求页切片，返回带真实 total 的分页结构。
     *
     * @param rows 过滤后的全部命中行
     * @param page 页码，从 1 开始
     * @param size 每页条数
     * @param <T>  行类型
     * @return 含 total / truncated 标记的分页结构
     */
    private static <T> SectionPage<T> slicePage(List<T> rows, int page, int size) {
        int total = rows.size();
        boolean truncated = total > 0 && total == MAX_SECTION_SIZE;
        int from = (page - 1) * size;
        List<T> pageRows = from >= total ? List.of()
                : rows.subList(from, Math.min(from + size, total));
        return truncated ? SectionPage.truncated(pageRows, total, page, size)
                : SectionPage.of(pageRows, total, page, size);
    }

    /**
     * 对内存候选集按请求页切片（仅切片，不含 total）。
     *
     * @param rows 过滤后的全部命中行
     * @param page 页码，从 1 开始
     * @param size 每页条数
     * @param <T>  行类型
     * @return 当前页数据，越界返回空列表
     */
    private static <T> List<T> slice(List<T> rows, int page, int size) {
        int from = (page - 1) * size;
        if (from >= rows.size()) {
            return List.of();
        }
        return rows.subList(from, Math.min(from + size, rows.size()));
    }

    /**
     * 由同一次采集的基础信息、磁盘与进程结果推导实时指标。
     *
     * @param provider 采集通道
     * @param host     目标主机
     * @param info     基础信息
     * @return 实时指标
     */
    private HostMetricsVO metrics(SystemInfoProvider provider, MsServerHost host, HostInfoVO info) {
        HostMetricsVO metrics = new HostMetricsVO();
        // 百分比 / 速率统一保留 1 位小数，避免下发长浮点（总量 / 计数为整数不收敛）
        metrics.setCpuPercent(round(value(info.getCpuPercent())));
        metrics.setMemoryTotalMb(value(info.getMemoryTotalMb()));
        metrics.setMemoryUsedMb(value(info.getMemoryUsedMb()));
        metrics.setMemoryPercent(round(value(info.getMemoryUsage())));
        metrics.setUptimeSec(value(info.getUptimeSec()));
        metrics.setNetworkPercent(round(value(info.getNetworkPercent())));
        metrics.setNetworkRxKb(round(value(info.getNetworkRxKb())));
        metrics.setNetworkTxKb(round(value(info.getNetworkTxKb())));
        metrics.setDiskReadKbs(round(value(info.getDiskReadKbs())));
        metrics.setDiskWriteKbs(round(value(info.getDiskWriteKbs())));
        metrics.setCollectTime(LocalDateTime.now().toString());
        // 硬件扩展字段随画像快照一并透出（历史落库与实时接口共用同一份口径，缺值保持 null）
        metrics.setGpuPercent(info.getGpuPercent());
        metrics.setCpuFreqMhz(info.getCpuFreqMhz());
        metrics.setCpuTempC(info.getCpuTempC());
        metrics.setCpuPowerW(info.getCpuPowerW());
        metrics.setGpuTempC(info.getGpuTempC());
        metrics.setGpuPowerW(info.getGpuPowerW());

        double diskTotal = 0.0;
        double diskUsed = 0.0;
        if (info.getDiskTotalGb() != null && info.getDiskTotalGb() > 0 && info.getDiskUsedGb() != null) {
            // 合并采集通道（Windows SSH）已随概览一次返回磁盘汇总，避免再发一次往返
            diskTotal = info.getDiskTotalGb();
            diskUsed = info.getDiskUsedGb();
        } else {
            List<DiskRowVO> disks = provider.disks(host);
            if (disks != null) {
                for (DiskRowVO disk : disks) {
                    diskTotal += disk.totalGb();
                    diskUsed += disk.usedGb();
                }
            }
        }
        metrics.setDiskTotalGb(round(diskTotal));
        metrics.setDiskUsedGb(round(diskUsed));
        metrics.setDiskPercent(diskTotal <= 0 ? 0.0 : round(diskUsed * 100.0 / diskTotal));

        if (info.getProcessCount() != null) {
            // 合并采集通道已随概览返回进程/线程总数
            metrics.setProcessCount(info.getProcessCount());
            metrics.setThreadCount(info.getThreadCount() == null ? 0 : info.getThreadCount());
        } else {
            ProcessSummaryVO summary = provider.processSummary(host);
            if (summary != null) {
                metrics.setProcessCount(summary.processCount());
                metrics.setThreadCount((int) summary.threadCount());
            }
        }
        // 句柄数：Windows 汇总各进程 HandleCount，POSIX 计打开文件句柄数；取不到留 -1
        metrics.setHandleCount(handleCount(provider, host));
        // 系统缓存与页面文件总量：底栏读数从 metrics 出口，避免只留在 info 里导致前端取不到
        if (info.getCachedBytes() != null) {
            metrics.setCachedBytes(info.getCachedBytes());
        }
        if (info.getPagefileTotalMb() != null) {
            metrics.setPagefileTotalMb(info.getPagefileTotalMb());
        }
        return metrics;
    }

    /**
     * 句柄数短期缓存：hostId → [采集时刻(ms), 值]。
     *
     * <p>{@link #refresh} 会被「画像手动刷新」与「AGENT 采集循环」
     * （{@code HostRealtimePushConfiguration} → pullSnapshot）两条路径调用；句柄数变化很慢，
     * 加一层短 TTL 免去采集循环每轮都多跑一条 PowerShell / {@code /proc} 命令。</p>
     */
    private final java.util.Map<Long, long[]> handleCache = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 句柄数缓存有效期（毫秒）
     */
    private static final long HANDLE_CACHE_TTL_MS = 15_000L;

    /**
     * 取主机句柄数（带短 TTL 缓存）；取不到返回 -1，绝不抛异常打断画像采集。
     *
     * @param provider 采集通道
     * @param host     目标主机
     * @return 句柄数
     */
    private long handleCount(SystemInfoProvider provider, MsServerHost host) {
        Long id = host.getId();
        if (id == null) {
            return provider.handleCount(host);
        }
        long now = System.currentTimeMillis();
        long[] hit = handleCache.get(id);
        if (hit != null && now - hit[0] < HANDLE_CACHE_TTL_MS) {
            return hit[1];
        }
        long value = provider.handleCount(host);
        handleCache.put(id, new long[]{now, value});
        return value;
    }

    /**
     * 把本次采集的指标快照写入主机历史表（附属能力，异常不外抛）。
     *
     * <p>只在「采集成功且指标有真实值」时写入：CPU / 内存 / 磁盘 / 进程数全为 0 的空快照
     * 一律跳过，避免把无指标的假数据写进历史。历史服务未装配时直接返回。
     * 写入成功后按小时节流触发一次保留策略清理（{@link HostHistoryService#prune()}），
     * 不自起调度。</p>
     *
     * @param hostId  主机标识
     * @param metrics 本次采集的指标快照
     */
    private void recordHistory(Long hostId, HostMetricsVO metrics) {
        if (hostId == null || metrics == null) {
            return;
        }
        boolean meaningful = metrics.getCpuPercent() > 0
                || metrics.getMemoryPercent() > 0
                || metrics.getDiskPercent() > 0
                || metrics.getProcessCount() > 0
                || metrics.getMemoryTotalMb() > 0;
        if (!meaningful) {
            log.debug("[profile] 指标为空，跳过主机历史写入 hostId={}", hostId);
            return;
        }
        try {
            HostHistoryService history = hostHistoryProvider.getIfAvailable();
            if (history == null) {
                return;
            }
            history.record(hostId, metrics);
        } catch (Exception e) {
            // 历史是附属能力：写入失败只记日志，不影响采集与落库主流程
            log.debug("[profile] 主机历史写入失败 hostId={}: {}", hostId, e.getMessage());
            return;
        }
        try {
            pruneHistoryIfDue();
        } catch (Exception e) {
            log.debug("[profile] 主机历史清理失败: {}", e.getMessage());
        }
    }

    /**
     * 按小时节流执行一次历史保留策略清理（时间 / 空间双上限由服务实现）。
     *
     * <p>用 {@link java.util.concurrent.atomic.AtomicLong} 抢占式更新，多线程采集下也只会
     * 有一个线程真正执行；清理异常由调用方吞掉，不影响采集。</p>
     */
    private void pruneHistoryIfDue() {
        long now = System.currentTimeMillis();
        long last = historyLastPruneAt.get();
        if (now - last < HISTORY_PRUNE_INTERVAL_MS) {
            return;
        }
        if (!historyLastPruneAt.compareAndSet(last, now)) {
            return;
        }
        HostHistoryService history = hostHistoryProvider.getIfAvailable();
        if (history != null) {
            history.prune();
        }
    }

    /**
     * 把采集到的硬件与用量快照写回主机台账。
     * @param host 主机
     * @param info 基础信息
     * @param metrics 实时指标
     * @param provider 参数
     * @return 返回值
    */
    private void persistSnapshot(MsServerHost host, HostInfoVO info, HostMetricsVO metrics, SystemInfoProvider provider) {
        if (notEmpty(info.getOsVersion())) {
            host.setServerHostOsVersion(info.getOsVersion());
        }
        if (notEmpty(info.getArch())) {
            host.setServerHostOsArch(info.getArch());
        }
        if (info.getCpuCores() != null && info.getCpuCores() > 0) {
            host.setServerHostCpuCores(info.getCpuCores());
        }
        if (info.getMemoryMb() != null && info.getMemoryMb() > 0) {
            host.setServerHostMemoryMb(info.getMemoryMb());
        }
        if (metrics.getDiskTotalGb() > 0) {
            host.setServerHostDiskGb((long) Math.round(metrics.getDiskTotalGb()));
        }
        if (notEmpty(info.getPrivateIp())) {
            host.setServerHostPrivateIp(info.getPrivateIp());
        }
        if (notEmpty(info.getPublicIp())) {
            host.setServerHostPublicIp(info.getPublicIp());
        }
        if (notEmpty(info.getHostCode())) {
            host.setServerHostCode(info.getHostCode());
        }
        if (notEmpty(info.getMac())) {
            host.setServerHostMac(info.getMac());
        }
        if (notEmpty(info.getHostname())) {
            host.setServerHostOsHostname(info.getHostname());
        }
        if (notEmpty(info.getJavaVersion())) {
            host.setServerHostJavaVersion(info.getJavaVersion());
        }
        if (info.getUptimeSec() != null && info.getUptimeSec() > 0) {
            host.setServerHostUptimeSec(info.getUptimeSec());
        }
        // 网卡完整列表落库：本机通道已内嵌，其余通道补一次采集
        List<NetworkInterfaceRowVO> nics = info.getNetworkInterfaces();
        if (CollectionUtils.isEmpty(nics)) {
            try {
                nics = provider.networkInterfaces(host);
            } catch (Exception ignore) {
                nics = java.util.Collections.emptyList();
            }
        }
        if (CollectionUtils.isNotEmpty(nics)) {
            try {
                host.setServerHostNetworks(objectMapper.writeValueAsString(nics));
            } catch (com.fasterxml.jackson.core.JsonProcessingException ignore) {
                // 序列化失败不阻断主流程
            }
        }
        host.setServerHostCpuUsage(metrics.getCpuPercent());
        host.setServerHostMemUsage(metrics.getMemoryPercent());
        host.setServerHostDiskUsage(metrics.getDiskPercent());
        host.setServerHostDiskReadKbs(metrics.getDiskReadKbs());
        host.setServerHostDiskWriteKbs(metrics.getDiskWriteKbs());
        host.setServerHostNetRxKbs(metrics.getNetworkRxKb());
        host.setServerHostNetTxKbs(metrics.getNetworkTxKb());
        // 采集产物落库：进程/线程/句柄/缓存/分页/GPU/主频/温度（快照接口据此回填，不再只存在于 live=true）
        if (metrics.getProcessCount() > 0) {
            host.setServerHostProcessCount(metrics.getProcessCount());
        }
        if (metrics.getThreadCount() > 0) {
            host.setServerHostThreadCount(metrics.getThreadCount());
        }
        if (metrics.getHandleCount() > 0) {
            host.setServerHostHandleCount(metrics.getHandleCount());
        }
        if (metrics.getCachedBytes() != null && metrics.getCachedBytes() > 0) {
            host.setServerHostCachedBytes(metrics.getCachedBytes());
        }
        if (info.getPagefileUsedMb() != null && info.getPagefileUsedMb() > 0) {
            host.setServerHostPagefileUsedMb(info.getPagefileUsedMb());
        }
        if (metrics.getPagefileTotalMb() != null && metrics.getPagefileTotalMb() > 0) {
            host.setServerHostPagefileTotalMb(metrics.getPagefileTotalMb());
        }
        if (info.getGpuPercent() != null) {
            host.setServerHostGpuPercent(info.getGpuPercent());
        }
        if (info.getCpuFreqMhz() != null && info.getCpuFreqMhz() > 0) {
            host.setServerHostCpuFreqMhz(info.getCpuFreqMhz());
        }
        if (info.getCpuTempC() != null) {
            host.setServerHostCpuTempC(info.getCpuTempC());
        }
        // CPU 型号 / 显卡型号 / 内存类型：画像「本机配置」卡片直接读台账这三列，之前从未落库
        if (notEmpty(info.getCpuName())) {
            host.setServerHostCpuName(info.getCpuName());
        }
        if (notEmpty(info.getGpu())) {
            host.setServerHostGpuModel(info.getGpu());
        }
        if (!notEmpty(host.getServerHostMemoryType())) {
            try {
                java.util.List<com.chua.starter.server.support.model.MemoryModuleRowVO> mods = provider.memoryModules(host);
                if (mods != null) {
                    for (com.chua.starter.server.support.model.MemoryModuleRowVO m : mods) {
                        if (m != null && notEmpty(m.memoryType())) {
                            host.setServerHostMemoryType(m.memoryType());
                            break;
                        }
                    }
                }
            } catch (Exception ignore) {
                // 内存条通道失败不影响其它采集产物
            }
        }
        // 软件实例：由进程列表按软件特征派生（同软件多实例按 PID），JSON 落库
        String softwareJson = deriveSoftware(provider, host);
        if (softwareJson != null) {
            host.setServerHostSoftware(softwareJson);
        }

        LocalDateTime now = LocalDateTime.now();
        host.setServerHostOnline(1);
        host.setServerHostOnlineTime(now);
        host.setServerHostLastCollectTime(now);
        if (isAgentProvider(provider)) {
            host.setServerHostAgentTime(now);
            host.setServerHostAgentInstalled(1);
            host.setServerHostAgentPort(agentClient.portOf(host));
            if (notEmpty(info.getAgentVersion())) {
                host.setServerHostAgentVersion(info.getAgentVersion());
            }
        }
        // 关键：不能把采集开始时加载的陈旧快照整行写回。该快照里的「用户/配置开关」
        // （SSH 开关、在线检测开关、采集开关/方式/间隔、延迟开关、远控开关、Agent 开关、启停状态）
        // 可能已被并发路径（用户保存、探测回写 sshEnabled 等）改过；整行写回会用旧值覆盖，
        // 实测表现为「用户把 win101 的 SSH 打开后，采集每 10~60s 又把它改回 0」，
        // 于是所有发布操作被「未开启 SSH」闸门周期性拦住。
        // saveCollectState 只提交采集产物列，用户配置列由台账侧保持库中现值。
        serverHostService.saveCollectState(host);
        // 采集成功即清掉历史失败原因（null 跳过策略会忽略该列，必须走显式置空）
        clearError(host.getId());
    }

    /**
     * 由通道进程列表派生软件实例 JSON。
     *
     * @param provider 采集通道
     * @param host     主机
     * @return 软件实例 JSON；无已知软件返回 null
     */
    private String deriveSoftware(SystemInfoProvider provider, MsServerHost host) {
        try {
            List<ProcessRowVO> procs = provider.processes(host, 1, 300);
            if (CollectionUtils.isEmpty(procs)) {
                return null;
            }
            List<com.chua.starter.server.support.software.SoftwareInstanceVO> list =
                    new java.util.ArrayList<>(procs.size());
            for (ProcessRowVO p : procs) {
                String cmd = p.command() != null && !p.command().isBlank()
                        ? p.command() : p.path();
                String type = com.chua.starter.server.support.software.SoftwareCatalog
                        .match(p.name(), cmd);
                if (type == null) {
                    continue;
                }
                list.add(com.chua.starter.server.support.software.SoftwareCatalog.instance(type,
                        (int) p.pid(), p.cpu(), p.memory(),
                        uptimeFromStart(p.startTime()), cmd == null ? p.name() : cmd));
            }
            return list.isEmpty() ? null : objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            log.debug("[profile] 软件派生失败 hostId={}: {}", host.getId(), e.getMessage());
            return null;
        }
    }

    /**
     * 由启动时间文本（yyyy-MM-dd HH:mm:ss）换算运行秒数，解析失败为 0。
     *
     * @param startTime 启动时间
     * @return 运行秒数
     */
    private static long uptimeFromStart(String startTime) {
        if (startTime == null || startTime.isBlank()) {
            return 0;
        }
        try {
            LocalDateTime start = LocalDateTime.parse(startTime, PROCESS_START_TIME_FORMAT
                    .withLocale(java.util.Locale.getDefault(java.util.Locale.Category.FORMAT)));
            return Math.max(0, java.time.Duration.between(start, LocalDateTime.now()).getSeconds());
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 采集回报的系统族与台账 osType 不一致时给出提示。
     * <p>
     * 不自动改写 osType：它决定走 SSH 还是 WinRM、绑定哪套凭据，静默改写会让下一次连接直接失败。
     * </p>
     *
     * @param host 主机
     * @param info 基础信息
     * @return 不一致时返回提示文案，一致时返回 null
     */
    private String osMismatch(MsServerHost host, HostInfoVO info) {
        String reported = info.getOs() == null ? "" : info.getOs().toUpperCase(Locale.ROOT);
        String recorded = host.getServerHostOsType() == null ? "" : host.getServerHostOsType().toUpperCase(Locale.ROOT);
        if (reported.isEmpty() || recorded.isEmpty() || CHANNEL_AGENT.equals(recorded) || "LOCAL".equals(recorded)) {
            // 台账里存的是接入方式时，osType 本身不表达平台，无从比对
            return null;
        }
        boolean same = (reported.contains("WINDOWS") && recorded.contains("WIN"))
                || (!reported.contains("WINDOWS") && !recorded.contains("WIN"));
        return same ? null : "采集回报系统为 " + info.getOs() + "，台账记录为 "
                + host.getServerHostOsType() + "，请确认远程通道配置";
    }

    /**
     * 主机是否经 Agent 接入。
     *
     * @param host 主机
     * @return 采集方式为 AGENT 时返回 true
     */
    private static boolean isAgentChannel(MsServerHost host) {
        return CHANNEL_AGENT.equalsIgnoreCase(host.getServerHostCollectMode());
    }

    /**
     * 实际服务本次采集的是否为 Agent 通道（按 Provider 实例判定，而非配置值）。
     *
     * @param provider 实际命中的采集实现
     * @return 为 AgentProvider 时返回 true
     */
    private static boolean isAgentProvider(SystemInfoProvider provider) {
        return provider instanceof AgentProvider;
    }

    /**
     * 记录通道访问失败原因。
     *
     * @param hostId 主机标识
     * @param reason 原因
     */
    private void markError(Long hostId, String reason) {
        MsServerHost host = new MsServerHost();
        host.setId(hostId);
        host.setServerHostAgentError(cut(reason));
        // 不在此把 agent_installed 置 0：installed 是部署生命周期状态（仅由部署=1/卸载=0 改变），
        // 一次瞬时采集超时/分区失败只记录原因，否则健康 Agent 会因偶发抖动被整体判不可用。
        // 只写自己负责的一列：整行写回会把这份快照里的 SSH 开关/采集开关等
        // 用户配置按旧值写回（用户刚改过就被覆盖），进而周期性阻断发布等操作。
        serverHostService.saveCollectState(host);
    }

    /**
     * 清除历史失败原因（必须显式置空：updateById 的字段策略会跳过 null）。
     *
     * @param hostId 主机标识
     */
    private void clearError(Long hostId) {
        if (hostId == null) {
            return;
        }
        serverHostService.clearAgentError(hostId);
    }

    /**
     * 文本非空判断。
     *
     * @param value 文本
     * @return 非空白返回 true
     */
    private static boolean notEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * 可空数值取值。
     *
     * @param value 原值
     * @return 数值，为空返回 0
     */
    private static double value(Double value) {
        return value == null ? 0.0 : value;
    }

    /**
     * 可空长整取值。
     *
     * @param value 原值
     * @return 数值，为空返回 0
     */
    private static long value(Long value) {
        return value == null ? 0L : value;
    }

    /**
     * 保留一位小数。
     *
     * @param value 原值
     * @return 归一后的值
     */
    private static double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * 截断过长的错误信息。
     *
     * @param text 原文
     * @return 截断结果
     */
    private String cut(String text) {
        if (text == null || text.isBlank()) {
            return "未知错误";
        }
        String one = text.replaceAll("\\s+", " ").trim();
        return one.length() > 480 ? one.substring(0, 480) : one;
    }

    @Override
    public ReturnResult<String> sysInformerQuery(Long hostId, String op, Integer pid) {
        return collectDeep(hostId, "System Informer 查询（" + op + "）",
                (provider, host) -> provider.sysInformerQuery(host, op, pid));
    }

    @Override
    public ReturnResult<com.chua.starter.server.support.model.ProcessDetailVO> processDetail(Long hostId, int pid) {
        return collectDeep(hostId, "进程详情",
                (provider, host) -> provider.processDetail(host, pid));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.ModuleRowVO>> processModules(Long hostId, int pid) {
        return collectDeep(hostId, "进程模块",
                (provider, host) -> provider.processModules(host, pid));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.HandleRowVO>> processHandles(Long hostId, int pid) {
        return collectDeep(hostId, "进程句柄",
                (provider, host) -> provider.processHandles(host, pid));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.GpuRowVO>> gpus(Long hostId) {
        return collectDeep(hostId, "GPU 列表",
                (provider, host) -> provider.gpus(host));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.SensorRowVO>> sensors(Long hostId) {
        return collectDeep(hostId, "传感器列表",
                (provider, host) -> provider.sensors(host));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.MappingRowVO>> processMappings(Long hostId, int pid) {
        return collectDeep(hostId, "进程内存映射",
                (provider, host) -> provider.processMappings(host, pid));
    }

    @Override
    public ReturnResult<com.chua.starter.server.support.model.CredentialVO> processCredential(Long hostId, int pid) {
        return collectDeep(hostId, "进程令牌",
                (provider, host) -> provider.processCredential(host, pid));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.MemoryModuleRowVO>> memoryModules(Long hostId) {
        return collectDeep(hostId, "内存条列表",
                (provider, host) -> provider.memoryModules(host));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.DiskIoRowVO>> diskIo(Long hostId) {
        return collectDeep(hostId, "磁盘 IO 计数",
                (provider, host) -> provider.diskIo(host));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.BatteryRowVO>> batteries(Long hostId) {
        return collectDeep(hostId, "电池列表",
                (provider, host) -> provider.batteries(host));
    }

    /**
     * 进程调用栈。
     *
     * <p>调用栈是排查卡死 / 死锁的主要手段，因此这里不做空集合兜底：
     * 平台取不到时由 provider 返回带原因的对象，前端据此显示真实原因。</p>
     *
     * @param hostId 主机标识
     * @param pid    进程 ID
     * @param tid    线程 ID，可空
     * @param kernel 是否要内核态栈
     * @return 调用栈
     */
    public ReturnResult<com.chua.starter.server.support.model.ProcessStackVO> processStack(
            Long hostId, int pid, Long tid, boolean kernel) {
        return collectDeep(hostId, "进程调用栈",
                (provider, host) -> provider.processStack(host, pid, tid, kernel));
    }

    @Override
    public ReturnResult<List<com.chua.starter.server.support.model.FindRowVO>> findHandlesOrModules(
            Long hostId, com.chua.starter.server.support.model.FindQuery query) {
        com.chua.starter.server.support.model.FindQuery q = query == null
                ? new com.chua.starter.server.support.model.FindQuery(null, null, null)
                : query;
        return collectDeep(hostId, "句柄 / DLL 反查",
                (provider, host) -> provider.findHandlesOrModules(host, q.keyword(), q.kind(), q.limit()));
    }

    @Override
    public ReturnResult<com.chua.starter.server.support.model.HostActionVO> releaseMemory(Long hostId, Integer pid) {
        return collect(hostId, (provider, host) -> provider.releaseMemory(host, pid));
    }

}
