package com.chua.starter.monitor.support.model.speedtest;

/**
 * 单个目标的测速结果（对外视图）。
 *
 * @param ip            目标 IP
 * @param port          目标端口
 * @param label         展示名
 * @param category      来源分类
 * @param bitsPerSecond 吞吐量（bit/s）
 * @param mbitsPerSecond 吞吐量（Mbit/s，界面展示口径）
 * @param jitterMillis  抖动（毫秒；未测得为 null）
 * @param lossPercent   丢包率（%）
 * @param status        状态：SUCCESS / FAILED / UNSUPPORTED
 * @param error         失败原因；成功为 null
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestResultVO(String ip,
                               int port,
                               String label,
                               String category,
                               long bitsPerSecond,
                               double mbitsPerSecond,
                               Double jitterMillis,
                               double lossPercent,
                               String status,
                               String error) {
}