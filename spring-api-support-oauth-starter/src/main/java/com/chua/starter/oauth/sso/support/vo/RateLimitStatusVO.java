package com.chua.starter.oauth.sso.support.vo;

/**
 * 全局限流运行状态
 *
 * <p>替代 {@code RateLimitManager#getStatus()} 原先返回的四键 {@code Map}，
 * 组件顺序沿用原 {@code put} 顺序：enabled、qps、burstSize、dimension。</p>
 *
 * @param enabled   是否启用限流
 * @param qps       每秒放行请求数
 * @param burstSize 允许突发的请求数
 * @param dimension 限流维度：global 或按用户维度
 *
 * @since 4.0.0.51
 * @author CH
 */
public record RateLimitStatusVO(
        boolean enabled,
        int qps,
        int burstSize,
        String dimension
) {
}
