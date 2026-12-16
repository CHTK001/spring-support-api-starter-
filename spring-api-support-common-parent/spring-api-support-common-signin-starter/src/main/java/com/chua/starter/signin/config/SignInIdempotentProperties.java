package com.chua.starter.signin.config;

import com.chua.starter.common.support.idempotent.IdempotentProperties;

/**
 * 签到模块的幂等配置（{@code plugin.signin.idempotent.*}）。
 *
 * <p><b>为什么单独建一个类型</b>：签到与打卡两个业务模块各自绑定不同前缀，若都直接注册
 * {@link IdempotentProperties}，容器里就有两个同类型 Bean（{@code signinIdempotentProperties} /
 * {@code attendanceIdempotentProperties}），任何按类型注入的地方都会
 * {@code NoUniqueBeanDefinitionException}（2026-12-16 启动失败实证）。
 * 子类继承后两者类型不同，按类型注入唯一确定，绑定语义与父类完全一致。</p>
 *
 * @since 4.0.0.51
 */
public class SignInIdempotentProperties extends IdempotentProperties {
}
