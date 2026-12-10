package com.chua.starter.server.support.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 主机基础信息视图。
 *
 * <p>四类采集通道（本机 OSHI / Agent HTTP / SSH / WinRM）的字段并集，通道给不出的字段为
 * {@code null}，前端按同一份契约渲染，无需区分来源。数值型字段统一在 Provider 侧完成量纲与
 * 类型收敛（如 SSH 把 {@code cpuCores} 解析成整数），不再以字符串下发。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Data
public class HostInfoVO {

    /**
     * 主机名
     */
    private String hostname;

    /**
     * 操作系统族（Windows/Linux/macOS），仅 Agent 通道可得
     */
    private String os;

    /**
     * 操作系统名称
     */
    private String osName;

    /**
     * 操作系统版本
     */
    private String osVersion;

    /**
     * 操作系统构建号或代号
     */
    private String osBuild;

    /**
     * CPU 架构，仅 Agent 通道可得
     */
    private String arch;

    /**
     * 逻辑核心数
     */
    private Integer cpuCores;

    /**
     * CPU 型号
     */
    private String cpuName;

    /**
     * 物理内存总量，单位 MB
     */
    private Long memoryMb;

    /**
     * 物理内存总量，单位 MB（本机通道字段）
     */
    private Long memoryTotalMb;

    /**
     * 已用内存，单位 MB（本机通道字段）
     */
    private Long memoryUsedMb;

    /**
     * 内存使用率（0-100，本机通道字段）
     */
    private Double memoryUsage;

    /**
     * 已用内存，单位 MB（SSH/WinRM 通道字段）
     */
    private Long memoryUsed;

    /**
     * CPU 使用率（0-100，SSH/WinRM 通道字段）
     */
    private Double cpuPercent;

    /**
     * 每个逻辑核心的占用率（0-100，下标即核序号），取不到为 {@code null}
     *
     * <p>Windows 取 {@code Win32_PerfFormattedData_PerfOS_Processor} 的数字实例，
     * 本机通道取 OSHI 的 {@code getProcessorCpuLoadBetweenTicks()}。空列表视同未采集。</p>
     */
    private List<Double> cpuCoreUsage;

    /**
     * CPU 当前主频，单位 MHz（{@code Win32_Processor.CurrentClockSpeed}），取不到为 {@code null}
     */
    private Double cpuFreqMhz;

    /**
     * CPU 温度，单位 ℃。
     *
     * <p>系统 WMI 只在部分机型给出 {@code Win32_PerfFormattedData_Counters_ThermalZoneInformation}
     * 的 {@code HighPrecisionTemperature}（0.1K），拿不到一律 {@code null}，不猜值。</p>
     */
    private Double cpuTempC;

    /**
     * CPU 功耗，单位 W。
     *
     * <p>需要厂商 SDK（Intel RAPL / AMD uProf / OpenHardwareMonitor 一类驱动），
     * 系统接口不提供，恒为 {@code null}。</p>
     */
    private Double cpuPowerW;

    /**
     * GPU 占用率（0-100，按 {@code \GPU Engine(*)\Utilization Percentage} 各实例求和并封顶 100），
     * 计数器不存在或无数据时为 {@code null}
     */
    private Double gpuPercent;

    /**
     * GPU 温度，单位 ℃；系统接口不提供，需厂商 SDK（nvidia-smi / AMD ADL），恒为 {@code null}
     */
    private Double gpuTempC;

    /**
     * GPU 功耗，单位 W；系统接口不提供，需厂商 SDK，恒为 {@code null}
     */
    private Double gpuPowerW;

    /**
     * 全机句柄总数（各进程 {@code HandleCount} 之和），取不到为 {@code null}
     */
    private Long handleCount;

    /**
     * 系统缓存字节数（{@code Win32_PerfFormattedData_PerfOS_Memory.CacheBytes}），取不到为 {@code null}
     */
    private Long cachedBytes;

    /**
     * 页面文件已用量，单位 MB（{@code Win32_PageFileUsage.CurrentUsage}，多分区求和），取不到为 {@code null}
     */
    private Long pagefileUsedMb;

    /**
     * 页面文件总量，单位 MB（{@code Win32_PageFileUsage.AllocatedBaseSize}，多分区求和），取不到为 {@code null}
     */
    private Long pagefileTotalMb;

    /**
     * 磁盘总容量，单位 GB
     */
    private Double diskTotalGb;

    /**
     * 磁盘已用容量，单位 GB（合并采集通道随概览一次返回）
     */
    private Double diskUsedGb;

    /**
     * 磁盘读取速率 KB/s（合并采集通道随概览一次返回）
     */
    private Double diskReadKbs;

    /**
     * 磁盘写入速率 KB/s（合并采集通道随概览一次返回）
     */
    private Double diskWriteKbs;

    /**
     * 进程总数（合并采集通道随概览一次返回）
     */
    private Integer processCount;

    /**
     * 线程总数（合并采集通道随概览一次返回）
     */
    private Integer threadCount;

    /**
     * 网络接收速率 KB/s
     */
    private Double networkRxKb;

    /**
     * 网络发送速率 KB/s
     */
    private Double networkTxKb;

    /**
     * 网络带宽使用率（0-100）
     */
    private Double networkPercent;

    /**
     * 公网地址
     */
    private String publicIp;

    /**
     * 主机编码（机器唯一标识：Windows MachineGuid / Linux machine-id / 硬件 UUID）
     */
    private String hostCode;

    /**
     * 内网地址
     */
    private String privateIp;

    /**
     * 网卡 MAC 地址
     */
    private String mac;

    /**
     * IPv4 默认网关
     */
    private String ipv4DefaultGateway;

    /**
     * Java 运行时版本，仅 Agent 通道可得
     */
    private String javaVersion;

    /**
     * Agent 版本，仅 Agent 通道可得
     */
    private String agentVersion;

    /**
     * Agent HTTP 端口，仅 Agent 通道可得
     */
    private Integer agentPort;

    /**
     * Agent 自身进程号，仅 Agent 通道可得
     */
    private Integer pid;

    /**
     * 开机时长，单位秒，仅 Agent 通道可得
     */
    private Long uptimeSec;

    /**
     * 采集时间文本，仅 Agent 通道可得
     */
    private String collectTime;

    /**
     * 可用的包管理器标识
     */
    private String packageManager;

    /**
     * GPU 型号描述，仅 SSH/WinRM 通道可得
     */
    private String gpu;

    /**
     * 本机网卡列表，仅本机通道内嵌
     */
    private List<NetworkInterfaceRowVO> networkInterfaces = new ArrayList<>();
}
