package com.chua.starter.system.pojo.restful;

import java.util.List;

/**
 * RESTful 实时统计快照
 *
 * <p>替代 {@code RestfulStatsCollector#snapshot()} 原先返回的
 * {@code Map<String, Object>}，组件顺序沿用原 {@code put} 顺序：
 * trend / summary / topUrls / topIps，与前端 {@code RestfulApiStats} 一致。</p>
 *
 * @param trend   秒级趋势点列表，按时间升序
 * @param summary 累计与窗口汇总
 * @param topUrls 接口排行，按请求数降序，最多取前若干条
 * @param topIps  来源 IP 排行，按请求数降序，最多取前若干条
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulApiStatsVO(
        List<RestfulTrendPointVO> trend,
        RestfulStatsSummaryVO summary,
        List<RestfulTopUrlVO> topUrls,
        List<RestfulTopIpVO> topIps
) {
}
