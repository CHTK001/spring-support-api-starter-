package com.chua.starter.signin.dto;

/**
 * 签到积分规则更新入参（管理员端）。
 *
 * <p>字段为 null 表示不修改；仅允许修改积分值、描述与启停，规则类型不可改。</p>
 *
 * @param points 奖励积分（非负）
 * @param description 规则描述
 * @param status 状态：1 启用 0 禁用
 *
 * @since 4.0.0.42
 */
public record SignInPointsRuleUpdateRequest(
        Integer points,
        String description,
        Integer status
) {
}
