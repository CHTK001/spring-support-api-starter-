package com.chua.starter.server.support.model;

/**
 * 主机画像历史曲线数据点。
 *
 * <p>{@code time} 为该帧代表的采集时间（聚合粒度大于 raw 时为该分组的代表时间）。
 * 原始采集里缺失的指标保持 {@code null}，前端按「—」展示；聚合帧里 {@code *Max}
 * 字段携带该分组的峰值，与均值同时给出，便于一眼看出抖动。</p>
 *
 * @param time         采集时间（ISO 文本）
 * @param cpuPercent   CPU 使用率（%，可空）
 * @param memPercent   内存使用率（%，可空）
 * @param memUsedMb    内存已用（MB，可空）
 * @param diskPercent  磁盘使用率（%，可空）
 * @param diskReadKbs  磁盘读取速率（KB/s，可空）
 * @param diskWriteKbs 磁盘写入速率（KB/s，可空）
 * @param netRxKb      网络接收速率（KB/s，可空）
 * @param netTxKb      网络发送速率（KB/s，可空）
 * @param processCount 进程数（可空）
 * @param threadCount  线程数（可空）
 * @param gpuPercent   GPU 使用率（%，可空）
 * @param cpuFreqMhz   CPU 当前频率（MHz，可空）
 * @param cpuTempC     CPU 温度（℃，可空）
 * @param cpuPowerW    CPU 功耗（W，可空）
 * @param gpuTempC     GPU 温度（℃，可空）
 * @param gpuPowerW    GPU 功耗（W，可空）
 * @param cpuMax       CPU 峰值（%，仅聚合帧给出，可空）
 * @param memMax       内存使用率峰值（%，仅聚合帧给出，可空）
 * @param diskMax      磁盘使用率峰值（%，仅聚合帧给出，可空）
 * @author CH
 * @since 4.0.0.58
 */
public record HostHistoryPointVO(String time,
                                 Double cpuPercent,
                                 Double memPercent,
                                 Long memUsedMb,
                                 Double diskPercent,
                                 Double diskReadKbs,
                                 Double diskWriteKbs,
                                 Double netRxKb,
                                 Double netTxKb,
                                 Integer processCount,
                                 Integer threadCount,
                                 Double gpuPercent,
                                 Double cpuFreqMhz,
                                 Double cpuTempC,
                                 Double cpuPowerW,
                                 Double gpuTempC,
                                 Double gpuPowerW,
                                 Double cpuMax,
                                 Double memMax,
                                 Double diskMax) {
}
