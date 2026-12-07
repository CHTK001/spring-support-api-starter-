package com.chua.starter.monitor.support.model.speedtest;

/**
 * 测速汇总（对外视图）。
 *
 * @param aggregateBitsPerSecond 合计吞吐量（bit/s）
 * @param aggregateMbitsPerSecond 合计吞吐量（Mbit/s，界面展示口径）
 * @param averageBitsPerSecond  成功目标吞吐量均值（bit/s）
 * @param averageMbitsPerSecond 成功目标吞吐量均值（Mbit/s）
 * @param total                 目标总数
 * @param success               成功数
 * @param failed                失败数
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestSummaryVO(long aggregateBitsPerSecond,
                                double aggregateMbitsPerSecond,
                                double averageBitsPerSecond,
                                double averageMbitsPerSecond,
                                int total,
                                int success,
                                int failed) {
}