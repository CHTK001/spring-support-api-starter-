package com.chua.starter.server.support.spi.impl;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.DigestUtils;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.server.support.model.DiskRowVO;
import com.chua.starter.server.support.model.EnvVarVO;
import com.chua.starter.server.support.model.FileEntryVO;
import com.chua.starter.server.support.model.HostActionVO;
import com.chua.starter.server.support.model.HostInfoVO;
import com.chua.starter.server.support.model.NetProcessRowVO;
import com.chua.starter.server.support.model.NetworkInterfaceRowVO;
import com.chua.starter.server.support.model.ProcessRowVO;
import com.chua.starter.server.support.model.ProcessSummaryVO;
import com.chua.starter.server.support.model.RemoteFileStatVO;
import com.chua.starter.server.support.model.ServiceRowVO;
import com.chua.starter.server.support.service.LocalSystemInfoService;
import com.chua.starter.server.support.util.HostPlatforms;
import com.chua.starter.server.support.spi.SystemInfoProvider;
import com.chua.starter.server.support.spi.HostOperationsRegistry;
import com.chua.starter.server.support.support.ConsoleOutput;
import com.chua.starter.server.support.support.ShellSupport;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.enums.HostCollectType;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * 本机 OSHI 系统信息 Provider（SPI 优先级最高）。
 *
 * <p>仅当主机显式选择 LOCAL 采集方式且地址确属本机时命中，数据由 {@link LocalSystemInfoService} 采集；
 * 文件、环境变量与命令执行走 JDK 本地能力。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Spi(value = "local", order = 400)
public class LocalOshiProvider implements SystemInfoProvider {

    /**
     * 本机进程深翻页的取数上限：命令行与路径按进程补全（Windows 实测约 39ms/进程），
     * 不设上限会让深页请求退化成全量补全
     */
    private static final int MAX_PROCESS_ROWS = 2000;

    /**
     * 本机采集服务，首次使用时从 Spring 容器解析
     */
    private volatile LocalSystemInfoService resolvedService;

    /**
     * 本机 Windows 性能扩展采集代理（延迟解析，可缺省：非 Windows 宿主不注册为可用）
     */
    private volatile com.chua.starter.server.support.perf.WindowsPerfAgent resolvedPerfAgent;

    /**
     * 懒取本机系统信息采集服务。
     *
     * @return 采集服务
     */
    private LocalSystemInfoService localService() {
        LocalSystemInfoService service = resolvedService;
        if (service == null) {
            service = SpringBeanUtils.getBean(LocalSystemInfoService.class);
            resolvedService = service;
        }
        return service;
    }

    /**
     * 目标主机是否显式选择本机自采集通道。
     *
     * @param host 目标主机
     * @return 采集方式为 LOCAL 且地址确属本机时返回 true
     */
    @Override
    public boolean supports(MsServerHost host) {
        if (host == null || host.getServerHostAddress() == null) {
            return false;
        }
        // 本实现优先级最高，若不校验采集方式就会把同机注册的 AGENT/SSH/WINRM 主机全部顶掉，
        // 采回来的其实是管控机自己的数据
        if (!HostCollectType.LOCAL.getCode().equalsIgnoreCase(host.getServerHostCollectMode())) {
            return false;
        }
        try {
            String addr = host.getServerHostAddress();
            if ("127.0.0.1".equals(addr) || "localhost".equals(addr)) {
                return true;
            }
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress ia : Collections.list(ni.getInetAddresses())) {
                    if (addr.equals(ia.getHostAddress())) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {
            // 枚举本机网卡失败只影响本机判定，不影响其他通道
        }
        return false;
    }

    /**
     * 本机通道直接读 JVM 的操作系统属性。
     *
     * @param host 目标主机
     * @return WINDOWS / LINUX / MAC
     */
    @Override
    public String platform(MsServerHost host) {
        return HostPlatforms.normalize(System.getProperty("os.name"));
    }

    @Override
    public HostInfoVO hostInfo(MsServerHost host) {
        // 按需画像刷新（点击刷新）：探测公网 IP；时间轮周期采集不探测
        HostInfoVO info = localService().getHostInfo(true);
        // 本机 Windows 性能计数器代理已在后台常驻刷新快照，这里只做内存合并（毫秒级）：
        // 把 OSHI 不提供的「系统缓存」「GPU 占用」并入概览，供画像 metrics 与性能页直接复用
        com.chua.starter.server.support.model.PerfSnapshotVO snap = perfSnapshot(false);
        if (info != null && snap != null) {
            if (snap.getMemory() != null && snap.getMemory().getCacheBytes() != null) {
                info.setCachedBytes(snap.getMemory().getCacheBytes());
            }
            // 处理器静态/计数器：主频、封装温度、功耗（OSHI 取不到时用快照真实值补齐，已有值不覆盖）
            com.chua.starter.server.support.model.PerfSnapshotVO.Cpu cpu = snap.getCpu();
            if (cpu != null) {
                if (info.getCpuPowerW() == null && cpu.getPowerW() != null) {
                    info.setCpuPowerW(cpu.getPowerW());
                }
                if (info.getCpuTempC() == null && cpu.getTemperatureC() != null) {
                    info.setCpuTempC(cpu.getTemperatureC());
                }
                if (info.getCpuFreqMhz() == null) {
                    Double mhz = cpu.getCurrentMhz() != null ? cpu.getCurrentMhz() : cpu.getAvgFreqMhz();
                    if (mhz != null && mhz > 0) {
                        info.setCpuFreqMhz(mhz);
                    }
                }
            }
            com.chua.starter.server.support.model.PerfSnapshotVO.Gpu gpu = snap.firstGpu();
            if (gpu != null) {
                if (gpu.getUsagePercent() != null) {
                    info.setGpuPercent(gpu.getUsagePercent());
                }
                if (info.getGpuTempC() == null && gpu.getTemperatureC() != null) {
                    info.setGpuTempC(gpu.getTemperatureC());
                }
                if (info.getGpuPowerW() == null && gpu.getPowerW() != null) {
                    info.setGpuPowerW(gpu.getPowerW());
                }
                if ((info.getGpu() == null || info.getGpu().isBlank())
                        && gpu.getName() != null && !gpu.getName().isBlank()) {
                    info.setGpu(gpu.getName());
                }
            }
        }
        return info;
    }

    /**
     * 取本机性能扩展采集代理（延迟解析 Spring Bean；未装配或非 Windows 返回 null）。
     *
     * @return 代理；不可用返回 null
     */
    private com.chua.starter.server.support.perf.WindowsPerfAgent perfAgent() {
        com.chua.starter.server.support.perf.WindowsPerfAgent cached = resolvedPerfAgent;
        if (cached != null) {
            return cached;
        }
        try {
            com.chua.starter.server.support.perf.WindowsPerfAgent bean =
                    SpringBeanUtils.getBean(com.chua.starter.server.support.perf.WindowsPerfAgent.class);
            resolvedPerfAgent = bean;
            return bean;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 本机 Linux 性能扩展采集代理（延迟解析，可缺省：非 Linux 宿主不注册为可用）
     */
    private volatile com.chua.starter.server.support.perf.LinuxPerfAgent resolvedLinuxPerfAgent;

    /**
     * 取本机 Linux 性能扩展采集代理（延迟解析 Spring Bean）。
     *
     * @return 代理；不可用返回 null
     */
    private com.chua.starter.server.support.perf.LinuxPerfAgent linuxPerfAgent() {
        com.chua.starter.server.support.perf.LinuxPerfAgent cached = resolvedLinuxPerfAgent;
        if (cached != null) {
            return cached;
        }
        try {
            com.chua.starter.server.support.perf.LinuxPerfAgent bean =
                    SpringBeanUtils.getBean(com.chua.starter.server.support.perf.LinuxPerfAgent.class);
            resolvedLinuxPerfAgent = bean;
            return bean;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 取本机性能扩展快照（Windows 读常驻 PowerShell 代理，Linux 读常驻 procfs 代理）。
     *
     * @param wait true 时允许等待首次冷启动（最多 4.5 秒）
     * @return 快照；不可用返回 null
     */
    private com.chua.starter.server.support.model.PerfSnapshotVO perfSnapshot(boolean wait) {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("linux")) {
            com.chua.starter.server.support.perf.LinuxPerfAgent linux = linuxPerfAgent();
            return linux == null ? null : linux.snapshot(wait ? 4500L : 0L);
        }
        com.chua.starter.server.support.perf.WindowsPerfAgent agent = perfAgent();
        if (agent == null) {
            return null;
        }
        return wait ? agent.snapshot(4500L) : agent.snapshot(0L);
    }

    @Override
    public List<ProcessRowVO> processes(MsServerHost host, int page, int pageSize) {
        int size = Math.max(pageSize, 1);
        int no = Math.max(page, 1);
        int need = Math.min(no * size, MAX_PROCESS_ROWS);
        List<ProcessRowVO> head = localService().getProcesses("", need);
        int from = (no - 1) * size;
        return from >= head.size() ? Collections.emptyList()
                : new ArrayList<>(head.subList(from, Math.min(from + size, head.size())));
    }

    @Override
    public ProcessSummaryVO processSummary(MsServerHost host) {
        return localService().getProcessSummary();
    }

    @Override
    public List<ServiceRowVO> services(MsServerHost host, int page, int pageSize) {
        List<ServiceRowVO> all = localService().getServices();
        int from = (page - 1) * pageSize;
        return from >= all.size() ? Collections.emptyList()
                : new ArrayList<>(all.subList(from, Math.min(from + pageSize, all.size())));
    }

    @Override
    public List<DiskRowVO> disks(MsServerHost host) {
        return localService().getDisks();
    }

    @Override
    public List<NetworkInterfaceRowVO> networkInterfaces(MsServerHost host) {
        return localService().getNetworkInterfaces();
    }

    @Override
    public List<NetProcessRowVO> netProcesses(MsServerHost host) {
        return localService().getNetworkConnections();
    }

    @Override
    public List<FileEntryVO> files(MsServerHost host, String path) {
        List<FileEntryVO> list = new ArrayList<>();
        File dir = new File(path);
        File[] children = dir.listFiles();
        if (children == null) {
            // 空目录与读不到是两回事：回空列表会让不存在的路径在页面上显示成「空目录」
            throw new IllegalStateException((dir.isDirectory() ? "目录不可读: " : "目录不存在: ") + path);
        }
        for (File f : children) {
            list.add(new FileEntryVO(
                    f.getName(),
                    f.isDirectory(),
                    f.length(),
                    new Date(f.lastModified()).toString(),
                    System.getProperty("user.name"),
                    "",
                    ""));
        }
        list.sort((a, b) -> {
            if (a.directory() != b.directory()) {
                return a.directory() ? -1 : 1;
            }
            return a.name().compareToIgnoreCase(b.name());
        });
        return list;
    }

    @Override
    public boolean uploadFile(MsServerHost host, String remotePath, InputStream data, long size) {
        try (FileOutputStream fos = new FileOutputStream(remotePath)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = data.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
            return true;
        } catch (Exception e) {
            // 只回 false 会让用户看到「写入失败: 路径」，分不清是目录不存在还是磁盘不可写
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    @Override
    public InputStream downloadFile(MsServerHost host, String remotePath) {
        try {
            return new FileInputStream(remotePath);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String exec(MsServerHost host, String cmd) {
        return exec(host, cmd, 25L);
    }

    /**
     * 在目标主机执行命令，按给定预算等待。
     *
     * @param host    目标主机
     * @param cmd     命令
     * @param seconds 等待预算（秒）
     * @return 标准输出内容
     */
    @Override
    public String exec(MsServerHost host, String cmd, long seconds) {
        // 经 shell 执行：管控端下发的命令普遍带管道、&& 与引号。
        // 用哪个 shell 由平台能力集 SPI 决定（Windows 走 cmd.exe 并切 UTF-8 代码页，
        // POSIX 走 /bin/sh），本方法不再自己判断平台。
        String[] shell = HostOperationsRegistry.localShell(platform(host), cmd);
        try {
            ProcessBuilder builder = new ProcessBuilder(shell);
            builder.redirectErrorStream(true);
            // 有界读取：分离出去的子进程继承同一个管道写端，readAllBytes 会读到它退出为止
            Process process = builder.start();
            String out = ConsoleOutput.read(process, Math.max(5L, seconds) * 1000L);
            int code = process.exitValue();
            if (code != 0) {
                String mark = ShellSupport.FAIL_MARK + ":本机退出码 " + code;
                return out == null || out.isBlank() ? mark : out + "\r\n" + mark;
            }
            return out;
        } catch (Exception e) {
            log.warn("[local] 命令执行失败 cmd={}: {}", cmd, e.getMessage());
            throw new IllegalStateException("本机命令执行失败: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()), e);
        }
    }

    @Override
    public RemoteFileStatVO statFile(MsServerHost host, String remotePath) {
        File f = new File(remotePath);
        if (!f.isFile()) {
            return RemoteFileStatVO.missing();
        }
        Long mtime = null;
        try {
            mtime = Files.getLastModifiedTime(f.toPath()).toMillis();
        } catch (Exception e) {
            log.debug("[local] 取 mtime 失败: {}", remotePath);
        }
        String md5 = null;
        try {
            md5 = DigestUtils.md5Hex(f.toPath());
        } catch (Exception e) {
            log.debug("[local] 取 md5 失败: {}", remotePath);
        }
        return new RemoteFileStatVO(true, f.length(), mtime, md5);
    }

    @Override
    public List<EnvVarVO> env(MsServerHost host) {
        return localService().getEnvVars();
    }

    @Override
    public boolean mkdir(MsServerHost host, String path) {
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Paths.get(path));
            return true;
        } catch (Exception e) {
            log.warn("[local] mkdir 失败 path={}: {}", path, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean delete(MsServerHost host, String path) {
        try {
            java.nio.file.Path p = java.nio.file.Paths.get(path);
            if (java.nio.file.Files.isDirectory(p)) {
                // 递归删除：深度优先删子项后再删目录本身
                try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(p)) {
                    walk.sorted(java.util.Comparator.reverseOrder()).forEach(c -> {
                        try {
                            java.nio.file.Files.deleteIfExists(c);
                        } catch (Exception ignored) {
                            // 单个条目删除失败不阻断整体流程
                        }
                    });
                }
                return !java.nio.file.Files.exists(p);
            }
            java.nio.file.Files.deleteIfExists(p);
            return true;
        } catch (Exception e) {
            log.warn("[local] delete 失败 path={}: {}", path, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean rename(MsServerHost host, String from, String to) {
        try {
            java.nio.file.Path src = java.nio.file.Paths.get(from);
            java.nio.file.Path target = java.nio.file.Paths.get(to);
            java.nio.file.Path parent = target.getParent();
            if (parent != null) {
                java.nio.file.Files.createDirectories(parent);
            }
            java.nio.file.Files.move(src, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            log.warn("[local] rename 失败 {} -> {}: {}", from, to, e.getMessage());
            return false;
        }
    }

    @Override
    public String sysInformerQuery(MsServerHost host, String op, Integer pid) {
        // Linux / macOS 同样有 sysinformer 原生产物，不再限定 Windows；不可用时由调用方回退 OSHI。
        com.chua.common.support.nativeapi.SysInformerSpi spi =
                com.chua.common.support.nativeapi.NativeServices.get(com.chua.common.support.nativeapi.SysInformerSpi.class);
        if (spi == null) {
            return null;
        }
        String args = pid == null ? "{}" : "{\"pid\":" + pid + "}";
        try {
            return spi.call(op, args);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public com.chua.starter.server.support.model.ProcessDetailVO processDetail(MsServerHost host, int pid) {
        String raw = sysInformerQuery(host, "process.detail", pid);
        if (raw == null) {
            return null;
        }
        requireOk(raw);
        return com.chua.starter.server.support.util.SysInformerMapper.processDetail(raw);
    }

    @Override
    public List<com.chua.starter.server.support.model.ModuleRowVO> processModules(MsServerHost host, int pid) {
        List<com.chua.starter.server.support.model.ModuleRowVO> rows = listOrNull(host, "process.modules", pid,
                com.chua.starter.server.support.util.SysInformerMapper::modules);
        return rows != null ? rows : SystemInfoProvider.super.processModules(host, pid);
    }

    @Override
    public List<com.chua.starter.server.support.model.HandleRowVO> processHandles(MsServerHost host, int pid) {
        List<com.chua.starter.server.support.model.HandleRowVO> rows = listOrNull(host, "process.handles", pid,
                com.chua.starter.server.support.util.SysInformerMapper::handles);
        return rows != null ? rows : SystemInfoProvider.super.processHandles(host, pid);
    }

    @Override
    public List<com.chua.starter.server.support.model.GpuRowVO> gpus(MsServerHost host) {
        // 原生库优先（枚举真实显示适配器与显存）；原生侧不稳定时（如远程会话下 EnumDisplayDevicesW
        // 枚举不到适配器）回退到本机性能计数器代理里的 GPU 条目，保证性能页有真实读数
        com.chua.starter.server.support.spi.SectionUnavailableException nativeError = null;
        List<com.chua.starter.server.support.model.GpuRowVO> nativeRows = null;
        try {
            nativeRows = listOrNull(host, "gpu.list", null,
                    com.chua.starter.server.support.util.SysInformerMapper::gpus);
            if (nativeRows != null && !nativeRows.isEmpty()) {
                return nativeRows;
            }
        } catch (com.chua.starter.server.support.spi.SectionUnavailableException e) {
            nativeError = e;
        }
        List<com.chua.starter.server.support.model.GpuRowVO> fallback = gpusFromPerf();
        if (fallback != null && !fallback.isEmpty()) {
            return fallback;
        }
        if (nativeError != null) {
            throw nativeError;
        }
        return nativeRows;
    }

    /**
     * 用本机性能扩展快照里的 GPU 条目组装 GPU 列表（显存已用为字节，与原生库口径一致）。
     *
     * @return GPU 行；快照不可用或无 GPU 时返回 null
     */
    private List<com.chua.starter.server.support.model.GpuRowVO> gpusFromPerf() {
        com.chua.starter.server.support.model.PerfSnapshotVO snap = perfSnapshot(false);
        if (snap == null || snap.getGpus() == null || snap.getGpus().isEmpty()) {
            return null;
        }
        List<com.chua.starter.server.support.model.GpuRowVO> rows = new ArrayList<>();
        for (com.chua.starter.server.support.model.PerfSnapshotVO.Gpu g : snap.getGpus()) {
            Long used = g.getMemoryUsed() != null && g.getMemoryUsed() > 0 ? g.getMemoryUsed() : null;
            rows.add(new com.chua.starter.server.support.model.GpuRowVO(
                    g.getVendor(), g.getName(), g.getMemoryTotal(), used, g.getUsagePercent(),
                    g.getTemperatureC(), g.getPowerW(), g.getDriverVersion()));
        }
        return rows;
    }

    @Override
    public List<com.chua.starter.server.support.model.SensorRowVO> sensors(MsServerHost host) {
        return listOrNull(host, "sensor.list", null,
                com.chua.starter.server.support.util.SysInformerMapper::sensors);
    }

    @Override
    public List<com.chua.starter.server.support.model.MappingRowVO> processMappings(MsServerHost host, int pid) {
        List<com.chua.starter.server.support.model.MappingRowVO> rows = listOrNull(host, "process.mappings", pid,
                com.chua.starter.server.support.util.SysInformerMapper::mappings);
        return rows != null ? rows : SystemInfoProvider.super.processMappings(host, pid);
    }

    @Override
    public com.chua.starter.server.support.model.CredentialVO processCredential(MsServerHost host, int pid) {
        String raw = sysInformerQuery(host, "process.credential", pid);
        if (raw == null) {
            return SystemInfoProvider.super.processCredential(host, pid);
        }
        requireOk(raw);
        return com.chua.starter.server.support.util.SysInformerMapper.credential(raw);
    }

    /**
     * 进程调用栈：原生库优先，取不到回退平台命令层。
     *
     * <p>{@code process.stack} 需要 {@code pid} 与可选的 {@code tid} / {@code kernel}，
     * 本类的 {@link #sysInformerQuery} 只带 pid，因此这里直接调 SPI 传完整参数。</p>
     */
    @Override
    public com.chua.starter.server.support.model.ProcessStackVO processStack(MsServerHost host, int pid,
                                                                            Long tid, boolean kernel) {
        com.chua.common.support.nativeapi.SysInformerSpi spi =
                com.chua.common.support.nativeapi.NativeServices.get(
                        com.chua.common.support.nativeapi.SysInformerSpi.class);
        if (spi != null) {
            StringBuilder args = new StringBuilder("{\"pid\":").append(pid)
                    .append(",\"kernel\":").append(kernel);
            if (tid != null && tid > 0) {
                args.append(",\"tid\":").append(tid);
            }
            args.append('}');
            String raw;
            try {
                raw = spi.call("process.stack", args.toString());
            } catch (Throwable e) {
                raw = null;
            }
            if (raw != null) {
                com.chua.starter.server.support.model.ProcessStackVO stack =
                        com.chua.starter.server.support.util.SysInformerMapper.stackTrace(raw);
                if (stack != null) {
                    return stack;
                }
            }
        }
        return SystemInfoProvider.super.processStack(host, pid, tid, kernel);
    }

    @Override
    public List<com.chua.starter.server.support.model.MemoryModuleRowVO> memoryModules(MsServerHost host) {
        List<com.chua.starter.server.support.model.MemoryModuleRowVO> rows =
                listOrNull(host, "memory.modules", null,
                        com.chua.starter.server.support.util.SysInformerMapper::memoryModules);
        return rows != null ? rows : SystemInfoProvider.super.memoryModules(host);
    }

    @Override
    public List<com.chua.starter.server.support.model.DiskIoRowVO> diskIo(MsServerHost host) {
        List<com.chua.starter.server.support.model.DiskIoRowVO> rows =
                listOrNull(host, "disk.io", null,
                        com.chua.starter.server.support.util.SysInformerMapper::diskIo);
        return rows != null ? rows : SystemInfoProvider.super.diskIo(host);
    }

    @Override
    public List<com.chua.starter.server.support.model.BatteryRowVO> batteries(MsServerHost host) {
        List<com.chua.starter.server.support.model.BatteryRowVO> rows =
                listOrNull(host, "battery.list", null,
                        com.chua.starter.server.support.util.SysInformerMapper::batteries);
        return rows != null ? rows : SystemInfoProvider.super.batteries(host);
    }

    /**
     * 深度能力列表采集：三态区分「通道不支持 / 能力不可用（带原因）/ 合法空结果」。
     *
     * <ul>
     *   <li>{@code sysInformerQuery == null}：原生库缺失或调用抛异常 → 返回 {@code null}，
     *       表示该通道没有这项能力；</li>
     *   <li>{@code ok=false}：库在、通道也支持，但这次读不到（无管理员权限、进程已退出、
     *       平台无该设备等）→ 抛 {@link SectionUnavailableException} 把原生侧原文交给前端；</li>
     *   <li>{@code ok=true}：返回映射结果，空数组是合法的「查到了 0 条」。</li>
     * </ul>
     *
     * @param host   目标主机
     * @param op     op 名
     * @param pid    进程 id，无进程维度传 null
     * @param mapper 信封到视图列表的映射
     * @param <T>    行类型
     * @return 列表；通道不支持返回 null
     */
    private <T> List<T> listOrNull(MsServerHost host, String op, Integer pid,
                                   java.util.function.Function<String, List<T>> mapper) {
        String raw = sysInformerQuery(host, op, pid);
        if (raw == null) {
            return null;
        }
        requireOk(raw);
        return mapper.apply(raw);
    }

    /**
     * 断言信封是 {@code ok=true}；否则把原生侧原因抛给上层。
     *
     * @param raw 原始 JSON 信封
     */
    private static void requireOk(String raw) {
        String error =
                com.chua.starter.server.support.util.SysInformerMapper.errorOf(raw);
        if (error != null) {
            throw new com.chua.starter.server.support.spi.SectionUnavailableException(error);
        }
    }

    @Override
    public List<com.chua.starter.server.support.model.FindRowVO> findHandlesOrModules(
            MsServerHost host, String keyword, String kind, int limit) {
        // process.list 取不到（原生库不可用）时返回 null：这是「通道不支持」，
        // 与「扫完了但没有匹配项」的空列表必须区分
        String listRaw = sysInformerQuery(host, "process.list", null);
        if (listRaw == null) {
            return null;
        }
        // ok=false 保留原生侧原文（如权限不足），不折回「通道不支持」
        requireOk(listRaw);
        com.fasterxml.jackson.databind.JsonNode data =
                com.chua.starter.server.support.util.SysInformerMapper.data(listRaw);
        if (data == null) {
            return null;
        }
        com.fasterxml.jackson.databind.JsonNode processes = data.isArray() ? data : data.path("rows");
        if (!processes.isArray()) {
            return null;
        }
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        int max = limit <= 0 ? 200 : Math.min(limit, 500);
        boolean wantHandle = kind == null || kind.isBlank() || "all".equalsIgnoreCase(kind)
                || "handle".equalsIgnoreCase(kind);
        boolean wantModule = kind == null || kind.isBlank() || "all".equalsIgnoreCase(kind)
                || "module".equalsIgnoreCase(kind) || "dll".equalsIgnoreCase(kind);
        List<com.chua.starter.server.support.model.FindRowVO> rows = new java.util.ArrayList<>();
        int visited = 0;
        int handleBudget = 60;
        // 按「进程」计失败与尝试数，不是按操作：kind=all 下一个进程会跑 module + handle
        // 两次读取，若按操作累加，失败数会是进程数的 1~2 倍，永远不满足「全部失败」判定。
        // attempted 只统计「真的发起了读取」的进程：kind=handle 超出句柄预算的进程
        // 一次都没试过，不能算进「全部失败」的分母。
        int failedProcs = 0;
        int attemptedProcs = 0;
        String lastReason = null;
        for (com.fasterxml.jackson.databind.JsonNode proc : processes) {
            if (rows.size() >= max || visited >= 200) {
                break;
            }
            int pid = proc.path("pid").asInt();
            String pname = proc.path("name").asText("");
            if (pid <= 0) {
                continue;
            }
            // 本进程任一操作抛异常即整进程记为失败（权限不足 / 进程已退出）
            boolean failedThisProc = false;
            boolean attemptedThisProc = false;
            if (wantModule) {
                attemptedThisProc = true;
                try {
                    List<com.chua.starter.server.support.model.ModuleRowVO> modules = processModules(host, pid);
                    if (modules != null) {
                        for (com.chua.starter.server.support.model.ModuleRowVO m : modules) {
                            if (match(kw, m.name(), m.path())) {
                                rows.add(new com.chua.starter.server.support.model.FindRowVO(
                                        pid, pname, "module", null, m.name(), m.path(), null, m.size()));
                            }
                            if (rows.size() >= max) {
                                break;
                            }
                        }
                    }
                } catch (com.chua.starter.server.support.spi.SectionUnavailableException e) {
                    // 单个进程读不到不中断全量扫描，只记原因
                    failedThisProc = true;
                    lastReason = e.getMessage();
                }
            }
            if (wantHandle && visited < handleBudget) {
                attemptedThisProc = true;
                try {
                    List<com.chua.starter.server.support.model.HandleRowVO> handles = processHandles(host, pid);
                    if (handles != null) {
                        for (com.chua.starter.server.support.model.HandleRowVO h : handles) {
                            if (match(kw, h.name(), h.kind(), h.id())) {
                                rows.add(new com.chua.starter.server.support.model.FindRowVO(
                                        pid, pname, "handle", h.kind(), h.name(), null, h.id(), null));
                            }
                            if (rows.size() >= max) {
                                break;
                            }
                        }
                    }
                } catch (com.chua.starter.server.support.spi.SectionUnavailableException e) {
                    failedThisProc = true;
                    lastReason = e.getMessage();
                }
            }
            if (attemptedThisProc) {
                attemptedProcs++;
            }
            if (failedThisProc) {
                failedProcs++;
            }
            visited++;
        }
        // 一条都没读到、且「尝试过的每个进程」都失败：结论是「读不到」而不是「没有匹配项」。
        // 分母用 attemptedProcs（真正发起过读取的进程），不是 visited（扫到的进程）——
        // kind=handle 时超出句柄预算的进程一次都没试，不能算进「全部失败」。
        if (rows.isEmpty() && failedProcs > 0 && failedProcs == attemptedProcs) {
            throw new com.chua.starter.server.support.spi.SectionUnavailableException(
                    lastReason == null ? "读取句柄 / 模块失败（可能需要管理员权限）" : lastReason);
        }
        return rows;
    }

    private static boolean match(String keyword, String... fields) {
        if (keyword == null || keyword.isEmpty()) {
            return true;
        }
        for (String field : fields) {
            if (field != null && field.toLowerCase().contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public HostActionVO releaseMemory(MsServerHost host, Integer pid) {
        boolean system = pid == null || pid <= 0;
        String kind = system ? "empty_system_working_sets" : "empty_working_set";
        String target = system ? "0" : String.valueOf(pid);
        com.chua.common.support.nativeapi.SysInformerSpi spi =
                com.chua.common.support.nativeapi.NativeServices.get(
                        com.chua.common.support.nativeapi.SysInformerSpi.class);
        if (spi == null) {
            return HostActionVO.fail("sysinformer 原生库不可用");
        }
        String args = "{\"kind\":\"" + kind + "\",\"target\":\"" + target + "\",\"arg\":0}";
        try {
            com.fasterxml.jackson.databind.JsonNode root =
                    new com.fasterxml.jackson.databind.ObjectMapper()
                            .readTree(spi.call("action.exec", args));
            boolean ok = root.path("ok").asBoolean(false)
                    && root.path("data").path("ok").asBoolean(false);
            String error = root.path("data").path("error").asText("");
            return ok
                    ? HostActionVO.ok(system ? "已请求释放全系统工作集" : "已释放进程 " + pid + " 的工作集")
                    : HostActionVO.fail("释放内存失败: " + error);
        } catch (Exception e) {
            return HostActionVO.fail("释放内存失败: " + e.getMessage());
        }
    }

}
