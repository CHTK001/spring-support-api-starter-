package com.chua.starter.signin.dto;

/**
 * 签到经验等级规则（管理员端视图）。
 *
 * @param id 规则标识；新建规则为 null
 * @param levelNo 等级序号，从 1 开始
 * @param xpThreshold 进入该等级所需累计经验（XP=累计签到积分）
 * @param title 等级称号
 * @param status 状态：1 启用 0 禁用
 *
 * @since 4.0.0.42
 */
public record SignInLevelRuleDTO(
        Long id,
        Integer levelNo,
        Integer xpThreshold,
        String title,
        Integer status
) {
}
