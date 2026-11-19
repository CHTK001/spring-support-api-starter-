package com.chua.starter.tenant.server.pojo;

/**
 * 服务统计数据
 *
 * <p>替代 {@code SysServiceController#statsForSysService()} 原先返回的
 * {@code {total, enabled, disabled}} 三键 {@code Map}。三个计数均取自
 * {@code selectCount}，即数据库中符合条件的记录数，与 {@code sys_service} 表一一对应。</p>
 *
 * @param total    服务总数
 * @param enabled  已启用服务数（{@code sys_service_status = 0}）
 * @param disabled 已禁用服务数（{@code sys_service_status = 1}）
 *
 * @since 4.0.0.51
 * @author CH
 */
public record ServiceStatsVO(
        Long total,
        Long enabled,
        Long disabled
) {
}
