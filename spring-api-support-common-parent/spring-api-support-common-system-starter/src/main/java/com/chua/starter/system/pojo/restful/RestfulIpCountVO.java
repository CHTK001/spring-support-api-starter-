package com.chua.starter.system.pojo.restful;

/**
 * RESTful 统计中的来源 IP 计数项
 *
 * <p>替代原先 {@code [{ip, count}]} 形式的 {@code Map}，字段名与前端
 * {@code RestfulIpCount} 一致。用于趋势点的本秒 IP 明细与 Top URL 的 IP 明细。</p>
 *
 * @param ip    来源客户端 IP
 * @param count 该 IP 的请求数
 *
 * @since 4.0.0
 * @author CH
 */
public record RestfulIpCountVO(
        String ip,
        long count
) {
}
