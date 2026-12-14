package com.chua.starter.system.support.policy;

import com.chua.starter.common.support.api.policy.PolicyApplyResult;
import com.chua.starter.common.support.api.policy.PolicyModule;
import com.chua.starter.common.support.api.policy.PolicyValues;
import com.chua.starter.system.support.SystemRateLimitManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * system 策略模块适配（注册进统一策略中心）。
 *
 * <p>system 已有完整的限流/黑白名单业务（{@code PolicyRateLimitFilter} +
 * {@code PolicyCacheService} + {@code SysPolicyController}），本适配器只做台账注册与
 * 全局限流热更新接线，不复制任何过滤逻辑：保存后直接调既有
 * {@link SystemRateLimitManager} 应用全局限流。规则级增删仍走既有
 * {@code /v2/policy/**} 接口。</p>
 *
 * <p>键：{@code globalEnabled}（全局限流总开关）、{@code globalQps}（全局每秒上限）、
 * {@code globalBurst}（突发额度）、{@code globalDimension}（维度）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemPolicyModule implements PolicyModule {

    /**
     * 模块键。
     */
    public static final String NAME = "system";

    /**
     * 全局限流管理器（既有业务入口）。
     */
    private final SystemRateLimitManager rateLimitManager;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String displayName() {
        return "限流与名单（system）";
    }

    @Override
    public List<String> keys() {
        return List.of("globalEnabled", "globalQps", "globalBurst", "globalDimension");
    }

    @Override
    public PolicyApplyResult apply(String trigger, Map<String, Object> config) {
        // 全局限流是既有业务：统一走管理器 update（与 /ratelimit/global/apply 同口径），
        // 缺失的项回落当前状态，绝不凭空写默认值覆盖既有热更新。
        if (config.containsKey("globalEnabled") || config.containsKey("globalQps")
                || config.containsKey("globalBurst") || config.containsKey("globalDimension")) {
            var status = rateLimitManager.getStatus();
            boolean enabled = PolicyValues.bool(config, "globalEnabled", status.enabled());
            int qps = (int) PolicyValues.number(config, "globalQps", status.qps());
            int burst = (int) PolicyValues.number(config, "globalBurst", status.burstSize());
            String dimension = PolicyValues.text(config, "globalDimension", status.dimension());
            rateLimitManager.update(enabled, qps, burst, dimension);
            log.info("[policy:system] 全局限流已应用: enabled={}, qps={}, burst={}, dimension={}",
                    enabled, qps, burst, dimension);
        }
        return PolicyApplyResult.ok(NAME);
    }
}
