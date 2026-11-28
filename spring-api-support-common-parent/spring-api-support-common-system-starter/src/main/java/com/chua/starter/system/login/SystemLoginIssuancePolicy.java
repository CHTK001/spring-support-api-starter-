package com.chua.starter.system.login;

import com.chua.starter.oauth.client.support.user.LoginIssuancePolicy;
import com.chua.starter.system.properties.SecondFactorProperties;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 统一阻止远程签发绕过首次身份验证或宿主二次认证。
 * @author CH
 */
@Component
@RequiredArgsConstructor
public class SystemLoginIssuancePolicy implements LoginIssuancePolicy {
    /** 只允许统一登录流程签发的可信认证方式。 */
    private static final Set<String> VERIFIED_TYPES = Set.of("WEB", "SMS", "EMAIL", "THIRD_PARTY");
    /** 二次认证开关。 */
    private final SecondFactorProperties properties;

    @Override
    public String rejectReason(String principal, String credential, String authType, Object ext) {
        String type = authType.toUpperCase(java.util.Locale.ROOT);
        boolean verified = ext instanceof Map<?, ?> map && Boolean.TRUE.equals(map.get("verifiedLogin"));
        boolean proofRequired = verified || properties.enabled() || Set.of("SMS", "EMAIL", "THIRD_PARTY").contains(type);
        if (!proofRequired) {
            return null;
        }
        if (!verified || !VERIFIED_TYPES.contains(type)) {
            return "请通过统一登录入口完成身份及二次认证";
        }
        // 这里只判入口；用户信息服务核销凭证并回读身份，不能在两处重复消费。
        return null;
    }
}
