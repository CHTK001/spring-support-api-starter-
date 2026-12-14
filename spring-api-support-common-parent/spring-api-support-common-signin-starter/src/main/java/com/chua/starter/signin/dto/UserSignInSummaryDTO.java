package com.chua.starter.signin.dto;

import java.time.LocalDate;

/**
 * 用户签到汇总 DTO（管理员端）。
 *
 * <p>签到天数、总积分、当前/最高连续与最近签到日期由 {@code sign_in_record} 聚合；
 * 用户名/昵称经底层用户查询契约补齐（宿主未装配时为空），等级由启用规则按累计积分换算。</p>
 *
 * @param userId 用户标识
 * @param userName 用户名（宿主未装配用户查询时为 null）
 * @param nickname 昵称（宿主未装配用户查询时为 null）
 * @param displayName 展示名称：昵称优先，其次用户名；均缺失时为 null
 * @param level 当前等级序号；经验关闭时为 null
 * @param levelTitle 当前等级称号；经验关闭时为 null
 * @param currentStreak 当前连续签到天数（最近一次签到记录的 streak）
 * @param maxStreak 历史最高连续签到天数
 * @param lastSignInDate 最近签到日期
 * @param signInDays 签到天数
 * @param totalPoints 累计总积分（= XP）
 *
 * @since 4.0.0.42
 */
public record UserSignInSummaryDTO(
        Long userId,
        String userName,
        String nickname,
        String displayName,
        Integer level,
        String levelTitle,
        Integer currentStreak,
        Integer maxStreak,
        LocalDate lastSignInDate,
        Integer signInDays,
        Integer totalPoints
) {
}
