package com.chua.starter.system.pojo.policy;

/**
 * 应用全局限流配置请求体
 *
 * <p>替代原先 {@code @RequestBody Map<String, Object>}。组件均可为 null，
 * 控制器按原逻辑回落默认值：{@code qps=100}、{@code burstSize=200}、
 * {@code dimension="global"}，{@code enabled} 缺省视为 {@code false}。</p>
 *
 * @param enabled   限流总开关，可为 null（视为 false）
 * @param qps       每秒允许通过的请求数，可为 null（默认 100）
 * @param burstSize 突发容量，可为 null（默认 200）
 * @param dimension 限流维度标识，可为 null（默认 global）
 *
 * @since 4.0.0
 * @author CH
 */
public record RateLimitGlobalApplyRequest(
        Boolean enabled,
        Integer qps,
        Integer burstSize,
        String dimension
) {
}
