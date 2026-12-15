package com.chua.starter.system.pojo.restful;

import java.util.List;

/**
 * RESTful 实时统计的秒级趋势点
 *
 * <p>替代 {@code RestfulStatsCollector#toTrendRow} 原先拼装的
 * {@code Map<String, Object>}，组件顺序沿用原 {@code put} 顺序：
 * second / count / success / fail / avgMs / qps / ips，与前端
 * {@code RestfulTrendPoint} 一致。</p>
 *
 * @param second  Unix 秒
 * @param count   本秒请求数（即窗口 RPS）
 * @param success 本秒成功数
 * @param fail    本秒失败数
 * @param avgMs   本秒平均耗时（毫秒），无请求时为 0
 * @param rps     本秒 RPS（现行口径），与 count 同值
 * @param qps     历史 QPS，与 rps 同值（兼容老消费方）
 * @param ips     本秒各来源 IP 请求数，按次数降序，最多取前若干条
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulTrendPointVO(
        long second,
        long count,
        long success,
        long fail,
        long avgMs,
        long rps,
        long qps,
        List<RestfulIpCountVO> ips
) {
}
