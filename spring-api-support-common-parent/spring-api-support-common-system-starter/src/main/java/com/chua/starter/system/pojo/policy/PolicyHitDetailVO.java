package com.chua.starter.system.pojo.policy;

import java.util.List;

/**
 * 单条策略的命中明细
 *
 * <p>替代 {@code PolicyHitCollector#detail} 原先拼装的 {@code Map<String, Object>}，
 * 组件顺序沿用原 {@code put} 顺序：total / firstTime / lastTime / topIps / trend，
 * 与前端 {@code PolicyHitDetail} 一致。</p>
 *
 * <p>{@code firstTime} / {@code lastTime} 使用包装类型是为了保留「无任何命中时为
 * null」的原有语义；有命中时累计器记录的是毫秒时间戳，故为 {@code Long}。</p>
 *
 * @param total     累计命中次数
 * @param firstTime 首次命中时间（毫秒时间戳），无命中时为 null
 * @param lastTime  最近一次命中时间（毫秒时间戳），无命中时为 null
 * @param topIps    来源 IP 排行，按命中次数降序，最多取前若干条
 * @param trend     分钟级趋势，按时间升序
 *
 * @since 4.0.0
 * @author CH
 */
public record PolicyHitDetailVO(
        long total,
        Long firstTime,
        Long lastTime,
        List<PolicyHitIpVO> topIps,
        List<PolicyHitTrendPointVO> trend
) {
}
