package com.chua.starter.signin.dto;

import java.util.List;

/**
 * 签到经验等级配置（管理员端视图）：开关 + 全部等级规则。
 *
 * @param enabled 经验等级开关；关闭时前端隐藏等级展示，签到积分照常发放
 * @param rules 等级规则（按 xpThreshold 升序）
 *
 * @since 4.0.0.42
 */
public record SignInLevelConfigDTO(
        boolean enabled,
        List<SignInLevelRuleDTO> rules
) {
    public SignInLevelConfigDTO {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
