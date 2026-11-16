package com.chua.starter.system.pojo.policy;

/**
 * 消息头拦截规则重载结果
 *
 * <p>替代原先 {@code Map.of("policyCount", ...)}，字段名与前端
 * {@code refreshHeaderRules()} 的返回类型一致。</p>
 *
 * @param policyCount 已装载的消息头拦截规则条数
 *
 * @since 4.0.0
 * @author CH
 */
public record HeaderRefreshVO(
        int policyCount
) {
}
