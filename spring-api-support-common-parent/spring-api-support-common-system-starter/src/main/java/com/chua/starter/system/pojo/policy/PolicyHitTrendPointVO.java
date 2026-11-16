package com.chua.starter.system.pojo.policy;

/**
 * 策略命中的分钟级趋势点
 *
 * <p>替代 {@code PolicyHitCollector.HitAccum#trend} 原先拼装的
 * {@code Map<String, Object>}，字段名与前端 {@code PolicyHitTrendPoint} 一致。</p>
 *
 * @param minute Unix 分钟（epoch 毫秒 / 60000）
 * @param time   该分钟起点对应的毫秒时间戳
 * @param count  该分钟内的命中次数
 *
 * @since 4.0.0
 * @author CH
 */
public record PolicyHitTrendPointVO(
        long minute,
        long time,
        long count
) {
}
