package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * JVM 运行时指标（堆/非堆/线程/CPU）
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的指标集合，字段名与原 Map 键
 * （heap/nonHeap/totalMemory/freeMemory/maxMemory/availableProcessors/systemLoadAverage/
 * threadCount/daemonThreadCount/peakThreadCount）完全一致，前端 JSON 契约不变。</p>
 *
 * @param heap                堆内存使用情况，不会为 null
 * @param nonHeap             非堆内存使用情况，不会为 null
 * @param totalMemory         当前 JVM 已分配的总内存字节数
 * @param freeMemory          当前 JVM 已分配内存中的空闲字节数
 * @param maxMemory           JVM 可用的最大内存字节数
 * @param availableProcessors JVM 可见的可用处理器数量
 * @param systemLoadAverage   系统最近一分钟平均负载；平台不支持时为 -1.0
 * @param threadCount         自 JVM 启动以来创建并启动过的线程总数
 * @param daemonThreadCount   当前存活守护线程数
 * @param peakThreadCount     自 JVM 启动或峰值重置以来的线程数峰值
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "JVM 运行时指标(堆/非堆/线程/CPU)")
public record JvmMetricsVO(
        @Schema(description = "堆内存使用情况") MemoryUsage heap,
        @Schema(description = "非堆内存使用情况") MemoryUsage nonHeap,
        @Schema(description = "已分配总内存(字节)") long totalMemory,
        @Schema(description = "已分配内存中的空闲量(字节)") long freeMemory,
        @Schema(description = "最大可用内存(字节)") long maxMemory,
        @Schema(description = "可用处理器数量") int availableProcessors,
        @Schema(description = "系统平均负载") double systemLoadAverage,
        @Schema(description = "累计启动线程总数") long threadCount,
        @Schema(description = "存活守护线程数") int daemonThreadCount,
        @Schema(description = "线程数峰值") int peakThreadCount
) {

    /**
     * 内存使用情况（堆或非堆）
     *
     * <p>字段名与原 Map 键（init/used/committed/max）一致。</p>
     *
     * @param init      初始申请内存字节数；未定义为 -1
     * @param used      已使用内存字节数
     * @param committed 已提交可用内存字节数
     * @param max       最大可用内存字节数；未定义为 -1
     */
    @Schema(description = "内存使用情况")
    public record MemoryUsage(
            @Schema(description = "初始申请内存(字节)") long init,
            @Schema(description = "已使用内存(字节)") long used,
            @Schema(description = "已提交内存(字节)") long committed,
            @Schema(description = "最大可用内存(字节)") long max
    ) {
    }
}
