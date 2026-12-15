package com.chua.starter.system.login;

import com.chua.starter.oauth.client.support.user.LoginIssuancePolicy;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 统一阻止远程签发绕过首次身份验证或宿主二次认证。
 *
 * <p>全局总闸已改为 Setting {@code other.secondFactor.enable}，
 * 本策略只判入口可信性，不再读 properties 总开关。</p>
 *
 * @author CH
 */
@Component
public class SystemLoginIssuancePolicy implements LoginIssuancePolicy {
    /** 只允许统一登录流程签发的可信认证方式。 */
    private static final Set<String> VERIFIED_TYPES = Set.of("WEB", "SMS", "EMAIL", "THIRD_PARTY");

    @Override
    public String rejectReason(String principal, String credential, String authType, Object ext) {
        String type = authType.toUpperCase(java.util.Locale.ROOT);
        boolean verified = ext instanceof Map<?, ?> map && Boolean.TRUE.equals(map.get("verifiedLogin"));
        boolean proofRequired = verified || Set.of("SMS", "EMAIL", "THIRD_PARTY").contains(type);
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
