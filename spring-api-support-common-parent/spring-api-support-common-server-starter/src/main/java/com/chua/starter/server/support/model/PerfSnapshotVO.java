package com.chua.starter.server.support.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 主机性能扩展快照（性能页专用）。
 *
 * <p>跨平台通道：</p>
 * <ul>
 *   <li>本机 Windows：常驻采集代理（{@code win-perf-agent.ps1}，PowerShell / CIM 性能计数器）；</li>
 *   <li>本机 Linux：常驻采集线程（{@code LinuxPerfAgent}，{@code /proc}、{@code /sys}、可选 nvidia-smi / smartctl）；</li>
 *   <li>远程 Windows（SSH / WinRM / Agent）：单次 PowerShell 探针，经通道 {@code exec} 执行并解析 JSON；</li>
 *   <li>远程 Linux（SSH / Agent）：单次 POSIX shell 探针（{@code /proc}、{@code /sys}），由 Java 侧解析。</li>
 * </ul>
 *
 * <p>所有字段「取不到即 {@code null}」，由前端显示「—」，不填 0 冒充；
 * 通道不支持的平台返回失败结果而不是空壳。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Data
public class PerfSnapshotVO {

    /**
     * 数据来源标识（local-windows / local-linux / remote-windows / remote-linux）
     */
    private String source;

    /**
     * 采集时刻文本（yyyy-MM-ddTHH:mm:ss）
     */
    private String collectedAt;

    /**
     * 处理器
     */
    private Cpu cpu;

    /**
     * 内存
     */
    private Memory memory;

    /**
     * 物理磁盘
     */
    private List<Disk> disks = new ArrayList<>();

    /**
     * 显示适配器
     */
    private List<Gpu> gpus = new ArrayList<>();

    /**
     * 电池
     */
    private List<Battery> batteries = new ArrayList<>();

    /**
     * 每个网络接口的实时吞吐（按接口名对齐 network 分区行）
     */
    private List<Net> nets = new ArrayList<>();

    /**
     * 取首块 GPU（没有返回 null）。
     *
     * @return 首块 GPU
     */
    public Gpu firstGpu() {
        return gpus == null || gpus.isEmpty() ? null : gpus.get(0);
    }

    /**
     * 处理器规格与计数器
     */
    @Data
    public static class Cpu {
        /** 厂商（Win32_Processor.Manufacturer / /proc/cpuinfo vendor_id） */
        private String vendor;
        /** 家族（十六进制文本，如 0x6） */
        private String family;
        /** 型号（十六进制文本，如 0x7E） */
        private String model;
        /** 步进（十进制文本） */
        private String stepping;
        /** 微码版本（十六进制文本，如 0xA6） */
        private String microcode;
        /** 插槽数（物理处理器个数） */
        private Integer sockets;
        /** 物理内核数 */
        private Integer physicalCores;
        /** 逻辑处理器数 */
        private Integer logicalCores;
        /** 基准频率（MHz） */
        private Double baseMhz;
        /** 固件虚拟化是否启用 */
        private Boolean virtualization;
        /** L1 缓存（KB） */
        private Long l1Kb;
        /** L2 缓存（KB） */
        private Long l2Kb;
        /** L3 缓存（KB） */
        private Long l3Kb;
        /** 内核时间占比（%） */
        private Double kernelPercent;
        /** 每逻辑核占用率（%，下标即核序号） */
        private List<Double> coreUsage = new ArrayList<>();
        /** 每逻辑核内核时间占比（%） */
        private List<Double> coreKernel = new ArrayList<>();
        /** 温度上限（℃，ACPI 热区 CriticalTripPoint / hwmon crit） */
        private Double temperatureLimitC;
        /** 当前主频（MHz：Win32_Processor.CurrentClockSpeed / cpufreq 当前平均） */
        private Double currentMhz;
        /** 平均核心频率（MHz，Linux cpufreq 当前各核平均） */
        private Double avgFreqMhz;
        /** 最高频率（MHz，硬件上限） */
        private Double maxFreqMhz;
        /** 封装功耗（W：RAPL energy_uj 增量 / hwmon power 输入） */
        private Double powerW;
        /** 长时功耗上限 PL1（W：RAPL constraint_0_power_limit_uw） */
        private Double pl1W;
        /** 短时功耗上限 PL2（W：RAPL constraint_1_power_limit_uw） */
        private Double pl2W;
        /** PL1 时间窗口（毫秒） */
        private Long pl1TimeWindowMs;
        /** PL2 时间窗口（毫秒） */
        private Long pl2TimeWindowMs;
        /** 标称热设计功耗（W，通道提供时才有值） */
        private Double tdpW;
        /** 核心电压 VID（V：hwmon in0_input / 通道提供时才有值） */
        private Double coreVoltageV;
        /** Ring 频率（MHz） */
        private Double ringFreqMhz;
        /** Ring 最高频率限制（MHz） */
        private Double ringMaxFreqMhz;
        /** Ring 最低频率限制（MHz） */
        private Double ringMinFreqMhz;
        /** Ring 倍频 */
        private Double ringRatio;
        /** 平均有效频率（MHz） */
        private Double avgEffectiveFreqMhz;
        /** 当前封装温度（℃：hwmon coretemp / k10temp Package 或 thermal_zone） */
        private Double temperatureC;
        /** 每核心温度（℃） */
        private List<Double> coreTempsC = new ArrayList<>();
        /** 指令集特性（小写标志，如 sse4_2 / avx2） */
        private List<String> instructionSets = new ArrayList<>();
    }

    /**
     * 内存计数器（字节）
     */
    @Data
    public static class Memory {
        /** 物理内存总量 */
        private Long totalBytes;
        /** 系统可见内存 */
        private Long visibleBytes;
        /** 为硬件保留（总量 − 可见量，钳制 ≥0） */
        private Long hardwareReservedBytes;
        /** 可用（Linux MemAvailable / Windows AvailableBytes） */
        private Long availableBytes;
        /** 系统缓存（CacheBytes / Linux Cached + SReclaimable） */
        private Long cacheBytes;
        /** 已提交（CommittedBytes / Linux Committed_AS） */
        private Long committedBytes;
        /** 提交上限（CommitLimit） */
        private Long commitLimitBytes;
        /** 分页缓冲池（Windows PoolPagedBytes / Linux Slab） */
        private Long poolPagedBytes;
        /** 非分页缓冲池（Windows PoolNonpagedBytes / Linux SUnreclaim） */
        private Long poolNonpagedBytes;
        /** 已修改页（ModifiedPageListBytes / Linux Dirty + Writeback） */
        private Long modifiedBytes;
        /** 备用（StandbyCache* / Linux Buffers + SReclaimable + Slab 可回收部分） */
        private Long standbyBytes;
        /** 空闲（FreeAndZeroPageListBytes / Linux MemFree） */
        private Long freeBytes;
        /** 已压缩（zswap / 系统提供对应计数器时才有值） */
        private Long compressedBytes;
    }

    /**
     * 物理磁盘（计数器 + 介质信息 + SMART）
     */
    @Data
    public static class Disk {
        /** 物理磁盘序号（0 起，与分区/采样缓冲下标对齐） */
        private Integer index;
        /** 设备名（如 sda / nvme0n1 / PhysicalDrive 序号） */
        private String device;
        /** 型号（如 WDC PC SN530 SDBPMPZ-256G-1001 / Samsung SSD 980 500GB） */
        private String model;
        /** 固件版本 */
        private String firmware;
        /** 序列号 */
        private String serial;
        /** 总线类型（NVMe / SATA / USB / …） */
        private String busType;
        /** 介质类型（SSD / HDD） */
        private String mediaType;
        /** 容量（字节） */
        private Long sizeBytes;
        /** 健康状态（Healthy / Warning / Unhealthy） */
        private String health;
        /** 分区样式（GPT / MBR） */
        private String partitionStyle;
        /** 卷（Windows 盘符如 C: / Linux 挂载点如 /、/boot） */
        private List<String> volumes = new ArrayList<>();
        /** 活动时间（%，封顶 100） */
        private Double activePercent;
        /** 平均响应时间（毫秒） */
        private Double avgResponseMs;
        /** 读取速率（KB/s） */
        private Double readKbps;
        /** 写入速率（KB/s） */
        private Double writeKbps;
        /** 累计读取字节 */
        private Long readTotalBytes;
        /** 累计写入字节 */
        private Long writeTotalBytes;
        /** 复合温度（℃；取不到为 null） */
        private Double temperatureC;
        /** 警告温度（℃，TemperatureMax / hwmon max） */
        private Double temperatureMaxC;
        /** 严重温度（℃，NVMe Critical Composite Temperature / hwmon crit） */
        private Double criticalTemperatureC;
        /** 寿命消耗（%，存储可靠性计数器 Wear / NVMe percentage_used） */
        private Double wearPercent;
        /** 通电小时数（PowerOnHours / NVMe power_on_hours） */
        private Long powerOnHours;
        /** 通电次数（NVMe power_cycles / 存储可靠性 StartStopCycleCount） */
        private Long powerCycles;
        /** 不安全关机次数（NVMe unsafe_shutdowns） */
        private Long unsafeShutdowns;
        /** 可用备用空间（%，NVMe available_spare） */
        private Double sparePercent;
        /** 可用备用空间阈值（%，NVMe available_spare_threshold） */
        private Double spareThresholdPercent;
        /** 不可纠正读错误（存储可靠性计数器 ReadErrorsUncorrected） */
        private Double readErrorsUncorrected;
        /** 不可纠正写错误（存储可靠性计数器 WriteErrorsUncorrected） */
        private Double writeErrorsUncorrected;
        /** 介质与数据完整性错误（NVMe media_errors；无值回落不可纠正错误合计） */
        private Long mediaErrors;
        /** 错误日志条目（NVMe num_err_log_entries） */
        private Long errorLogEntries;
        /** 控制器忙碌时间（分钟，NVMe controller_busy_time） */
        private Long controllerBusyMinutes;
        /** 主机读取命令数（NVMe host_read_commands） */
        private Long hostReadCommands;
        /** 主机写入命令数（NVMe host_write_commands） */
        private Long hostWriteCommands;
        /** 读取数据单位（NVMe data_units_read，1 单位 = 512000 字节） */
        private Long dataUnitsRead;
        /** 写入数据单位（NVMe data_units_written） */
        private Long dataUnitsWritten;
        /** 温度传感器 1（℃，NVMe temp_sensor_1） */
        private Double sensor1C;
        /** 温度传感器 2（℃，NVMe temp_sensor_2） */
        private Double sensor2C;
        /** 警告温度累计时间（分钟，NVMe warning_temp_time） */
        private Long warningTempTimeMin;
        /** 严重温度累计时间（分钟，NVMe critical_comp_time） */
        private Long criticalTempTimeMin;
        /** 热管理温度 1 转换次数（NVMe thermal_mgmt_t1_transitions） */
        private Long thermalMgmtT1Transitions;
        /** 热管理温度 2 转换次数（NVMe thermal_mgmt_t2_transitions） */
        private Long thermalMgmtT2Transitions;
        /** 热管理温度 1 总时间（分钟，NVMe thermal_mgmt_t1_total_time） */
        private Long thermalMgmtT1TimeMin;
        /** 热管理温度 2 总时间（分钟，NVMe thermal_mgmt_t2_total_time） */
        private Long thermalMgmtT2TimeMin;
        /** 逻辑扇区大小（字节） */
        private Long logicalSectorBytes;
        /** 物理扇区大小（字节） */
        private Long physicalSectorBytes;
    }

    /**
     * 网络接口实时吞吐
     */
    @Data
    public static class Net {
        /** 接口名（与 network 分区的 displayName 对齐） */
        private String name;
        /** 接收速率（KB/s） */
        private Double rxKbps;
        /** 发送速率（KB/s） */
        private Double txKbps;
    }

    /**
     * 显示适配器
     */
    @Data
    public static class Gpu {
        /** 名称（如 Intel(R) UHD Graphics / NVIDIA GeForce GTX 1650） */
        private String name;
        /** 厂商（Intel / NVIDIA / AMD） */
        private String vendor;
        /** 驱动版本 */
        private String driverVersion;
        /** 驱动日期（yyyy-MM-dd） */
        private String driverDate;
        /** 利用率（%，各引擎实例求和并封顶 100） */
        private Double usagePercent;
        /** 显存总量（字节；取不到为 null） */
        private Long memoryTotal;
        /** 专用显存已用（字节） */
        private Long memoryUsed;
        /** 共享显存已用（字节） */
        private Long sharedUsed;
        /** 温度（℃） */
        private Double temperatureC;
        /** 最高温度（℃） */
        private Double maxTemperatureC;
        /** 风扇转速（%） */
        private Double fanPercent;
        /** 当前功耗（W） */
        private Double powerW;
        /** 功耗上限（W） */
        private Double powerLimitW;
        /** 核心频率（MHz） */
        private Double coreFreqMhz;
        /** 最高核心频率（MHz） */
        private Double maxCoreFreqMhz;
        /** 显存频率（MHz） */
        private Double memFreqMhz;
        /** 最高显存频率（MHz） */
        private Double maxMemFreqMhz;
        /** DirectX 版本（驱动声明） */
        private String directXVersion;
        /** 引擎利用率明细 */
        private List<Engine> engines = new ArrayList<>();
    }

    /**
     * GPU 引擎利用率
     */
    @Data
    public static class Engine {
        /** 引擎类型（3D / Copy / VideoDecode / VideoProcessing / GDI Render…） */
        private String type;
        /** 利用率（%，同类型各进程求和） */
        private Double utilization;
    }

    /**
     * 电池
     */
    @Data
    public static class Battery {
        /** 名称 / 型号（如 5B10W138 / BAT0） */
        private String name;
        /** 电量（%） */
        private Double percentage;
        /** 状态：charging / discharging / full / idle */
        private String state;
        /** 电压（V） */
        private Double voltageV;
        /** 满充容量（mWh） */
        private Double fullChargeMah;
        /** 设计容量（mWh；系统不提供为 null） */
        private Double designMah;
        /** 循环次数 */
        private Integer cycleCount;
        /** 温度（℃） */
        private Double temperatureC;
        /** 出厂日期（yyyy-MM-dd / yyyy-MM，固件不提供为 null） */
        private String manufactureDate;
        /** 剩余放电时间（秒） */
        private Long timeToEmptySec;
        /** 剩余充满时间（秒） */
        private Long timeToFullSec;
        /** 化学类型 */
        private String chemistry;
        /** 厂商 */
        private String manufacturer;
        /** 型号 */
        private String model;
        /** 序列号 */
        private String serial;
    }
}
