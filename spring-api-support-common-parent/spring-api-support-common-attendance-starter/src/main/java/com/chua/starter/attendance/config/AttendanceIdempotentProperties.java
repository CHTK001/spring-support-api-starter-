package com.chua.starter.attendance.config;

import com.chua.starter.common.support.idempotent.IdempotentProperties;

/**
 * 打卡模块的幂等配置（{@code plugin.attendance.idempotent.*}）。
 *
 * <p><b>为什么单独建一个类型</b>：签到与打卡各自绑定不同前缀，若都注册父类型
 * {@link IdempotentProperties}，容器里会出现两个同类型 Bean 并让按类型注入
 * {@code NoUniqueBeanDefinitionException}（2026-12-16 启动失败实证）。
 * 子类继承后类型唯一，配置绑定语义不变。</p>
 *
 * @since 4.0.0.51
 */
public class AttendanceIdempotentProperties extends IdempotentProperties {
}
