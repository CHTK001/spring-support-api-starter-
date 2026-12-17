package com.chua.starter.system.support.stepup;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记「需要二次验证」的高危端点。
 *
 * <p>请求必须携带 {@code POST /v2/security/step-up} 签发的短期令牌（默认头
 * {@code X-Step-Up-Token}），否则拦截器返回 403 + {@code X-Step-Up-Required: 1}。
 * 可标在方法或控制器类上；关闭 {@code plugin.security.step-up.enabled} 时整体放行。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface RequireStepUp {
}
