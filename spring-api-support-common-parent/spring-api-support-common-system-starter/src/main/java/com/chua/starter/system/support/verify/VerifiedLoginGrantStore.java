package com.chua.starter.system.support.verify;

import com.chua.common.support.lang.json.Json;
import com.chua.common.support.utils.DigestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.oauth.client.support.enums.AuthType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * 业务侧已完成身份及二次验证后，供远程 OAuth 核销的短期一次性凭证。
 * 两端必须使用同一可信共享 KV；用户 ID 或 ext 不构成认证凭据。
 * @author CH
 */
@Component
@RequiredArgsConstructor
public class VerifiedLoginGrantStore {
    /** 凭证键前缀。 */
    private static final String PREFIX = "auth:verified-login:";
    /** 最长存活一分钟，不跟随客户端参数调整。 */
    private static final Duration TTL = Duration.ofMinutes(1);
    /** 与验证码相同的可信共享存储。 */
    private final VerifyCodeStorage storage;

    /**
     * 签发只供指定用户及认证方式核销的凭证。
     * @param userId 已验证用户
     * @param type 认证类型
     * @return 不可预测的一次性凭证
     */
    public String issue(Integer userId, AuthType type) {
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        Grant grant = new Grant(userId, type, System.currentTimeMillis() + TTL.toMillis());
        if (!storage.engine().compareAndSet(key(token), null, Json.toJson(grant), TTL)) {
            throw new IllegalStateException("可信登录凭证创建失败");
        }
        return token;
    }

    /**
     * 原子消费可信凭证，错误用户或类型也不能复用凭证。
     * @param token 服务端签发的凭证
     * @param userId 本次请求的用户
     * @param type 本次请求的认证类型
     * @return 校验并核销成功
     */
    public boolean consume(String token, Integer userId, AuthType type) {
        if (StringUtils.isBlank(token) || token.length() > 100) {
            return false;
        }
        var engine = storage.engine();
        String key = key(token);
        String value = engine.get(key);
        if (value == null || !engine.compareAndSet(key, value, null, null)) {
            return false;
        }
        Grant grant = Json.fromJson(value, Grant.class);
        return grant != null && grant.expiresAt() > System.currentTimeMillis()
                && grant.userId().equals(userId) && grant.type() == type;
    }

    /** @return 不包含凭证原文的存储键 */
    private String key(String token) {
        return PREFIX + DigestUtils.sha256(token);
    }

    /**
     * 可信签发快照。
     * @param userId 已验证用户 ID
     * @param type 已验证认证类型
     * @param expiresAt 到期毫秒
     */
    public record Grant(Integer userId, AuthType type, long expiresAt) {
    }
}
