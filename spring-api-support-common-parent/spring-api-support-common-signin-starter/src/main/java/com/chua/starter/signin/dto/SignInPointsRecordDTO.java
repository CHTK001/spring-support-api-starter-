package com.chua.starter.signin.dto;

import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 签到积分流水（管理员端与用户端共用视图）。
 *
 * <p>每行对应一次规则发放；{@code balanceAfter} 为该行之后累计积分，
 * 由查询时按时间升序回填，前端据此解释经验来源，不自行累计展示。</p>
 *
 * @param id 流水标识
 * @param userId 用户标识
 * @param signDate 关联签到日期
 * @param ruleType 规则类型：DAILY_SIGN / STREAK_BONUS_3 / STREAK_BONUS_7 / STREAK_BONUS_30
 * @param ruleDescription 规则描述
 * @param points 本次积分
 * @param balanceAfter 本行发放后的累计积分
 * @param createTime 流水创建时间
 *
 * @since 4.0.0.42
 */
public record SignInPointsRecordDTO(
        Long id,
        Long userId,
        LocalDate signDate,
        String ruleType,
        String ruleDescription,
        Integer points,
        Integer balanceAfter,
        LocalDateTime createTime
) {
}
