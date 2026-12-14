package com.chua.starter.signin.dto;

import java.util.List;

/**
 * 签到积分规则（管理员端视图）。
 *
 * @param id 规则标识
 * @param type 规则类型：DAILY_SIGN / STREAK_BONUS_3 / STREAK_BONUS_7 / STREAK_BONUS_30
 * @param points 奖励积分（= 经验）
 * @param description 规则描述
 * @param status 状态：1 启用 0 禁用
 *
 * @since 4.0.0.42
 */
public record SignInPointsRuleDTO(
        Long id,
        String type,
        Integer points,
        String description,
        Integer status
) {
}
