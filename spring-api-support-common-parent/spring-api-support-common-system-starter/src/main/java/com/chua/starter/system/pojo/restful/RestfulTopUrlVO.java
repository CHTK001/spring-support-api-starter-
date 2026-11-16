package com.chua.starter.system.pojo.restful;

import java.util.List;

/**
 * RESTful 统计的 Top URL 条目
 *
 * <p>替代 {@code RestfulStatsCollector#snapshot} 中拼装的 {@code Map}，组件顺序
 * 沿用原 {@code put} 顺序：key / url / method / count / success / fail / avgMs / ips，
 * 与前端 {@code RestfulTopUrl} 一致。</p>
 *
 * @param key     接口标识（方法 + 路径模板）
 * @param url     接口路径
 * @param method  HTTP 方法
 * @param count   请求数
 * @param success 成功数
 * @param fail    失败数
 * @param avgMs   平均耗时（毫秒），无请求时为 0
 * @param ips     该接口的来源 IP 明细，按次数降序，最多取前若干条
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulTopUrlVO(
        String key,
        String url,
        String method,
        long count,
        long success,
        long fail,
        long avgMs,
        List<RestfulIpCountVO> ips
) {
}
