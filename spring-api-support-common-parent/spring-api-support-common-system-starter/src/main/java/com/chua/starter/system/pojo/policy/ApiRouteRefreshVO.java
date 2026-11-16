package com.chua.starter.system.pojo.policy;

/**
 * 接口停用/转发策略重载结果
 *
 * <p>替代原先 {@code Map.of("routeCount", ..., "policyCount", ...)}，
 * 字段名与前端 {@code refreshApiRoute()} 的返回类型一致。</p>
 *
 * @param routeCount  重新采集到的已注册路由条数
 * @param policyCount 已装载的接口停用/转发策略条数
 *
 * @since 4.0.0
 * @author CH
 */
public record ApiRouteRefreshVO(
        int routeCount,
        int policyCount
) {
}
