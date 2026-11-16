package com.chua.starter.system.pojo.policy;

/**
 * 全局限流状态
 *
 * <p>替代 {@code SystemRateLimitManager#getStatus()} 原先返回的
 * {@code Map<String, Object>}，字段名与前端 {@code RateLimitGlobal}
 * （pages/system/src/api/types.ts）一致。</p>
 *
 * @param enabled   限流总开关
 * @param qps       每秒允许通过的请求数
 * @param burstSize 突发容量（当前仅回显，未参与令牌桶构造）
 * @param dimension 限流维度标识，全局接口固定为 global
 *
 * @since 4.0.0
 * @author CH
 */
public record RateLimitGlobalVO(
        boolean enabled,
        int qps,
        int burstSize,
        String dimension
) {
}
