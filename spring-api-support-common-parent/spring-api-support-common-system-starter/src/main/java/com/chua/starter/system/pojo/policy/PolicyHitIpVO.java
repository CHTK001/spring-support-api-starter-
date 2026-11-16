package com.chua.starter.system.pojo.policy;

/**
 * 策略命中的来源 IP 排行项
 *
 * <p>替代 {@code PolicyHitCollector.HitAccum#ipRank} 原先拼装的
 * {@code Map<String, Object>}，字段名与前端 {@code PolicyHitIp} 一致。</p>
 *
 * @param ip    来源客户端 IP
 * @param count 该 IP 的命中次数
 *
 * @since 4.0.0
 * @author CH
 */
public record PolicyHitIpVO(
        String ip,
        long count
) {
}
