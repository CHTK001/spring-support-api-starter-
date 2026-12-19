package com.chua.starter.server.support.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 本机性能扩展快照（性能页专用）。
 *
 * <p>本机 Windows 通道由常驻采集代理（{@code win-perf-agent.ps1}，经 PowerShell / CIM
 * 性能计数器）产出，覆盖 Argus 性能页需要的静态规格与实时计数器：CPU 静态规格与内核时间、
 * 内存构成（备用 / 已修改 / 空闲 / 缓冲池 / 已提交）、物理磁盘计数器与介质信息、
 * GPU 引擎利用率与显存、电池电压 / 满充容量 / 循环次数。</p>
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
     * 数据来源标识（本机 Windows 通道为 local-windows）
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
     * 每个网络接口的实时吞吐（Win32_PerfFormattedData_Tcpip_NetworkInterface，按接口名对齐）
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
        /** 厂商（Win32_Processor.Manufacturer，如 GenuineIntel） */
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
        /** 基准频率（MHz，Win32_Processor.MaxClockSpeed） */
        private Double baseMhz;
        /** 固件虚拟化是否启用 */
        private Boolean virtualization;
        /** L1 缓存（KB） */
        private Long l1Kb;
        /** L2 缓存（KB） */
        private Long l2Kb;
        /** L3 缓存（KB） */
        private Long l3Kb;
        /** 内核时间占比（%，Win32_PerfFormattedData_PerfOS_Processor._Total.PercentPrivilegedTime） */
        private Double kernelPercent;
        /** 每逻辑核占用率（%，下标即核序号） */
        private List<Double> coreUsage = new ArrayList<>();
        /** 每逻辑核内核时间占比（%） */
        private List<Double> coreKernel = new ArrayList<>();
        /** 温度上限（℃，ACPI 热区 CriticalTripPoint；固件不提供为 null） */
        private Double temperatureLimitC;
    }

    /**
     * 内存计数器（字节）
     */
    @Data
    public static class Memory {
        /** 物理内存总量（Win32_ComputerSystem.TotalPhysicalMemory） */
        private Long totalBytes;
        /** 系统可见内存（Win32_OperatingSystem.TotalVisibleMemorySize × 1024） */
        private Long visibleBytes;
        /** 为硬件保留（总量 − 可见量，钳制 ≥0） */
        private Long hardwareReservedBytes;
        /** 可用（AvailableBytes = 备用 + 空闲） */
        private Long availableBytes;
        /** 系统缓存（CacheBytes） */
        private Long cacheBytes;
        /** 已提交（CommittedBytes） */
        private Long committedBytes;
        /** 提交上限（CommitLimit） */
        private Long commitLimitBytes;
        /** 分页缓冲池（PoolPagedBytes） */
        private Long poolPagedBytes;
        /** 非分页缓冲池（PoolNonpagedBytes） */
        private Long poolNonpagedBytes;
        /** 已修改页（ModifiedPageListBytes） */
        private Long modifiedBytes;
        /** 备用（StandbyCacheCore + NormalPriority + Reserve） */
        private Long standbyBytes;
        /** 空闲（FreeAndZeroPageListBytes） */
        private Long freeBytes;
        /** 已压缩（系统提供对应计数器时才有值） */
        private Long compressedBytes;
    }

    /**
     * 物理磁盘（计数器 + 介质信息）
     */
    @Data
    public static class Disk {
        /** 物理磁盘序号（PerfDisk 实例前缀 / Get-PhysicalDisk.DeviceId） */
        private Integer index;
        /** 型号（如 WDC PC SN530 SDBPMPZ-256G-1001） */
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
        /** 卷（盘符，如 ["C:", "D:"]） */
        private List<String> volumes = new ArrayList<>();
        /** 活动时间（%，PercentDiskTime，封顶 100） */
        private Double activePercent;
        /** 平均响应时间（毫秒，AvgDisksecPerTransfer × 1000） */
        private Double avgResponseMs;
        /** 读取速率（KB/s，DiskReadBytesPersec ÷ 1024） */
        private Double readKbps;
        /** 写入速率（KB/s，DiskWriteBytesPersec ÷ 1024） */
        private Double writeKbps;
        /** 累计读取字节（RawData.DiskReadBytesPersec 原始累计值） */
        private Long readTotalBytes;
        /** 累计写入字节 */
        private Long writeTotalBytes;
        /** 温度（℃；由 SYSTEM 级特权采集器写入 priv-snapshot.json 后合并，取不到为 null） */
        private Double temperatureC;
        /** 警告温度（℃，存储可靠性计数器 TemperatureMax） */
        private Double temperatureMaxC;
        /** 寿命消耗（%，存储可靠性计数器 Wear） */
        private Double wearPercent;
        /** 通电小时数（存储可靠性计数器 PowerOnHours；固件不报为 null） */
        private Long powerOnHours;
        /** 不可纠正读错误（存储可靠性计数器 ReadErrorsUncorrected） */
        private Double readErrorsUncorrected;
        /** 不可纠正写错误（存储可靠性计数器 WriteErrorsUncorrected） */
        private Double writeErrorsUncorrected;
    }

    /**
     * 网络接口实时吞吐
     */
    @Data
    public static class Net {
        /** 接口名（与 network 分区的 displayName 对齐，如 Realtek 8822CE Wireless LAN 802.11ac PCI-E NIC） */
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
        /** 名称（如 Intel(R) UHD Graphics） */
        private String name;
        /** 厂商（Intel / NVIDIA / AMD） */
        private String vendor;
        /** 驱动版本 */
        private String driverVersion;
        /** 驱动日期（yyyy-MM-dd） */
        private String driverDate;
        /** 利用率（%，各引擎实例求和并封顶 100） */
        private Double usagePercent;
        /** 专用显存已用（字节） */
        private Long memoryUsed;
        /** 共享显存已用（字节） */
        private Long sharedUsed;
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
        /** 名称 / 型号（如 5B10W138） */
        private String name;
        /** 电量（%） */
        private Double percentage;
        /** 状态：charging / discharging / full / idle */
        private String state;
        /** 电压（V） */
        private Double voltageV;
        /** 满充容量（mWh，BatteryFullChargedCapacity） */
        private Double fullChargeMah;
        /** 设计容量（mWh，BatteryStaticData；系统不提供为 null） */
        private Double designMah;
        /** 循环次数（BatteryCycleCount） */
        private Integer cycleCount;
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
