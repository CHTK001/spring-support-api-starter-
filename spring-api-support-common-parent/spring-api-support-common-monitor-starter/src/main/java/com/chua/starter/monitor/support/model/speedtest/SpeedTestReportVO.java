package com.chua.starter.monitor.support.model.speedtest;

import java.util.List;

/**
 * 一次测速的完整报告（对外视图）。
 *
 * @param results 逐目标明细
 * @param summary 汇总（总计模式填充；per-ip 模式为空汇总）
 * @author CH
 * @since 4.0.0.51
 */
public record SpeedTestReportVO(List<SpeedTestResultVO> results, SpeedTestSummaryVO summary) {
}