package com.chua.starter.signin.dto;

import java.util.List;

/**
 * 经验等级配置保存入参（管理员端）。
 *
 * <p>保存语义为全量替换等级规则：按 xpThreshold 升序重排并校验首级门槛为 0、
 * 门槛严格递增；{@code enabled} 为经验等级总开关。</p>
 *
 * @param enabled 经验等级开关
 * @param rules 等级规则全量列表
 *
 * @since 4.0.0.42
 */
public record SignInLevelConfigUpdateRequest(
        Boolean enabled,
        List<SignInLevelRuleDTO> rules
) {
    public SignInLevelConfigUpdateRequest {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
