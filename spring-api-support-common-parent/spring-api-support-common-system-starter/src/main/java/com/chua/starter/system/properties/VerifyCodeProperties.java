package com.chua.starter.system.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * 短信、邮件共用的验证码存储与校验策略。
 *
 * @param kvEngine KV Bean 名称；留空按类型取默认引擎
 * @param ttl 验证码有效期；{@code permanent=true} 时忽略（码永不过期、用后即失效）
 * @param permanent 永久有效开关：true 时验证码不设 TTL，校验成功后立即消费删除
 * @param sendInterval 同渠道、同目标的重发间隔，跨业务场景共用
 * @param length 数字验证码位数
 * @param maxAttempts 单个验证码的最大错误次数
 * @author CH
 */
@ConfigurationProperties(prefix = "plugin.system.verify-code")
public record VerifyCodeProperties(
        @DefaultValue("") String kvEngine,
        @DefaultValue("5m") Duration ttl,
        @DefaultValue("false") boolean permanent,
        @DefaultValue("60s") Duration sendInterval,
        @DefaultValue("6") int length,
        @DefaultValue("5") int maxAttempts) {

    /** 校验配置边界，拒绝零有效期、无限重试及无法输入的码长。 */
    public VerifyCodeProperties {
        kvEngine = kvEngine == null ? "" : kvEngine.trim();
        if (!permanent && (ttl == null || ttl.compareTo(Duration.ofSeconds(1)) < 0
                || ttl.compareTo(Duration.ofDays(1)) > 0)) {
            throw new IllegalArgumentException("验证码 ttl 必须在 1 秒至 1 天之间");
        }
        if (sendInterval == null || sendInterval.compareTo(Duration.ofSeconds(1)) < 0
                || sendInterval.compareTo(Duration.ofDays(1)) > 0) {
            throw new IllegalArgumentException("验证码 send-interval 必须在 1 秒至 1 天之间");
        }
        if (length < 4 || length > 6 || maxAttempts < 1 || maxAttempts > 100) {
            throw new IllegalArgumentException("验证码 length 必须为 4 至 6，max-attempts 必须为 1 至 100");
        }
    }
}
