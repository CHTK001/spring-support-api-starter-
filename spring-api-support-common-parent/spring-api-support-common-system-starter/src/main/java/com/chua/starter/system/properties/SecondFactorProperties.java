package com.chua.starter.system.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 登录二次认证策略。
 * @param enabled 总开关，默认关闭
 * @param channel 验证渠道：{@code SMS}（手机号）或 {@code EMAIL}（邮箱）；目标必须已在账号上绑定
 * @param ttl 挑战有效期
 * @author CH
 */
@ConfigurationProperties(prefix = "plugin.system.security.second-factor")
public record SecondFactorProperties(@DefaultValue("false") boolean enabled,
                                     @DefaultValue("SMS") String channel,
                                     @DefaultValue("5m") Duration ttl) {
    /** 配置错误必须明确失败，不能静默跳过二次认证。 */
    public SecondFactorProperties {
        channel = channel == null ? "SMS" : channel.trim().toUpperCase(java.util.Locale.ROOT);
        if (!"SMS".equals(channel) && !"EMAIL".equals(channel)) {
            throw new IllegalArgumentException("二次认证仅支持 SMS 或 EMAIL 渠道：" + channel);
        }
        if (ttl == null || ttl.compareTo(Duration.ofSeconds(30)) < 0
                || ttl.compareTo(Duration.ofMinutes(15)) > 0) {
            throw new IllegalArgumentException("二次认证 ttl 必须在 30 秒至 15 分钟之间");
        }
    }
}
