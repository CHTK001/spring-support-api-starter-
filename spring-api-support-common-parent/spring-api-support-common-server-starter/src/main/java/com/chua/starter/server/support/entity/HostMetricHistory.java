package com.chua.starter.server.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 主机画像指标历史实体
 * <p>
 * 对应表 {@code host_metric_history}，由宿主在既有采集 / 推送链路里经
 * {@code HostHistoryService#record} 写入；同一主机同一采集时间只保留一条。
 * 实体类按 MyBatis-Plus 契约保留可变 Bean 形态（不适用 record）。
 * </p>
 *
 * @author CH
 * @since 4.0.0.58
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "主机画像指标历史")
@TableName("host_metric_history")
public class HostMetricHistory {

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    @Schema(description = "主键", example = "1")
    private Long id;

    /**
     * 主机标识（server_host.id）
     */
    @TableField("host_id")
    @Schema(description = "主机标识", example = "1")
    private Long hostId;

    /**
     * 采集时间（同一 host + collect_time 只留一条）
     */
    @TableField("collect_time")
    @Schema(description = "采集时间")
    private java.time.LocalDateTime collectTime;

    /**
     * CPU 使用率（%）
     */
    @TableField("cpu_percent")
    @Schema(description = "CPU使用率%", example = "12.50")
    private Double cpuPercent;

    /**
     * 内存使用率（%）
     */
    @TableField("mem_percent")
    @Schema(description = "内存使用率%", example = "45.30")
    private Double memPercent;

    /**
     * 内存已用（MB）
     */
    @TableField("mem_used_mb")
    @Schema(description = "内存已用MB", example = "8192")
    private Long memUsedMb;

    /**
     * 磁盘使用率（%）
     */
    @TableField("disk_percent")
    @Schema(description = "磁盘使用率%", example = "68.00")
    private Double diskPercent;

    /**
     * 磁盘读取速率（KB/s）
     */
    @TableField("disk_read_kbs")
    @Schema(description = "磁盘读取速率KB/s", example = "128.50")
    private Double diskReadKbs;

    /**
     * 磁盘写入速率（KB/s）
     */
    @TableField("disk_write_kbs")
    @Schema(description = "磁盘写入速率KB/s", example = "64.00")
    private Double diskWriteKbs;

    /**
     * 网络接收速率（KB/s）
     */
    @TableField("net_rx_kb")
    @Schema(description = "网络接收速率KB/s", example = "1024.00")
    private Double netRxKb;

    /**
     * 网络发送速率（KB/s）
     */
    @TableField("net_tx_kb")
    @Schema(description = "网络发送速率KB/s", example = "256.00")
    private Double netTxKb;

    /**
     * 进程数
     */
    @TableField("process_count")
    @Schema(description = "进程数", example = "231")
    private Integer processCount;

    /**
     * 线程数
     */
    @TableField("thread_count")
    @Schema(description = "线程数", example = "3120")
    private Integer threadCount;

    /**
     * GPU 使用率（%，通道不支持时为 null）
     */
    @TableField("gpu_percent")
    @Schema(description = "GPU使用率%(可空)")
    private Double gpuPercent;

    /** CPU 频率（MHz，可空） */
    @TableField("cpu_freq_mhz")
    @Schema(description = "CPU频率MHz(可空)")
    private Double cpuFreqMhz;

    /** CPU 温度（℃，可空） */
    @TableField("cpu_temp_c")
    @Schema(description = "CPU温度℃(可空)")
    private Double cpuTempC;

    /** CPU 功耗（W，可空） */
    @TableField("cpu_power_w")
    @Schema(description = "CPU功耗W(可空)")
    private Double cpuPowerW;

    /** GPU 温度（℃，可空） */
    @TableField("gpu_temp_c")
    @Schema(description = "GPU温度℃(可空)")
    private Double gpuTempC;

    /** GPU 功耗（W，可空） */
    @TableField("gpu_power_w")
    @Schema(description = "GPU功耗W(可空)")
    private Double gpuPowerW;

    /**
     * 落库时间
     */
    @TableField("created_at")
    @Schema(description = "落库时间")
    private java.time.LocalDateTime createdAt;
}
