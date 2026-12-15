package com.chua.starter.system.pojo.restful;

/**
 * RESTful 统计汇总
 *
 * <p>替代 {@code RestfulStatsCollector#snapshot} 中拼装的 {@code Map}，组件顺序
 * 沿用原 {@code put} 顺序，与前端 {@code RestfulStatsSummary} 一致。</p>
 *
 * @param total         累计请求总数
 * @param success       累计成功数
 * @param fail          累计失败数
 * @param avgMs         累计平均耗时（毫秒），无请求时为 0
 * @param windowCount   滑动窗口内请求数
 * @param windowSuccess 滑动窗口内成功数
 * @param windowFail    滑动窗口内失败数
 * @param windowAvgMs  滑动窗口内平均耗时（毫秒），无请求时为 0
 * @param windowRps     滑动窗口内 RPS（现行口径），与 windowCount 同值
 * @param windowQps     历史窗口 QPS，与 windowRps 同值（兼容老消费方）
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulStatsSummaryVO(
        long total,
        long success,
        long fail,
        long avgMs,
        long windowCount,
        long windowSuccess,
        long windowFail,
        long windowAvgMs,
        long windowRps,
        long windowQps
) {
}
