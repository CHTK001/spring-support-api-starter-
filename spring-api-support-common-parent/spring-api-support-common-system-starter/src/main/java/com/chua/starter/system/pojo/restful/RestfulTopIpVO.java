package com.chua.starter.system.pojo.restful;

/**
 * RESTful 统计的来源 IP 排行条目
 *
 * <p>替代 {@code RestfulStatsCollector#snapshot} 中拼装的 {@code Map}，组件顺序
 * 沿用原 {@code put} 顺序：ip / count / success / fail / avgMs / lastTime / topUrl，
 * 与前端 {@code RestfulTopIp} 一致。</p>
 *
 * @param ip       来源客户端 IP
 * @param count    请求数
 * @param success  成功数
 * @param fail     失败数
 * @param avgMs    平均耗时（毫秒），无请求时为 0
 * @param lastTime 最近一次请求时间（毫秒时间戳）
 * @param topUrl   该 IP 请求最多的接口标识，无记录时为空字符串
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulTopIpVO(
        String ip,
        long count,
        long success,
        long fail,
        long avgMs,
        long lastTime,
        String topUrl
) {
}
