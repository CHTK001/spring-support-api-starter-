package com.chua.starter.signin.dto;

import java.time.LocalDate;

/**
 * 用户签到汇总的 SQL 投影行（仅聚合列，6 列）。
 *
 * <p>为什么单独建一个类型：记录类型在 MyBatis 里按<b>构造器参数个数</b>自动映射，
 * 而 {@link UserSignInSummaryDTO} 是 11 参规范视图（含用户名称/等级等非 SQL 列），
 * 直接用它接 6 列聚合结果会抛
 * {@code Constructor auto-mapping ... takes '11' arguments, but there are only '6' columns}
 * （2026-12-16 线上 500 的真实原因）。聚合查询一律用本投影，名称与等级由服务层补齐。</p>
 *
 * <p>字段顺序必须与 {@code SignInRecordMapper.xml#selectUserSummaryPage} 的列顺序一致：
 * userId, signInDays, totalPoints, maxStreak, lastSignInDate, currentStreak。</p>
 *
 * @param userId         用户标识
 * @param signInDays     签到天数
 * @param totalPoints    累计总积分
 * @param maxStreak      历史最高连续天数
 * @param lastSignInDate 最近签到日期
 * @param currentStreak  当前连续天数
 *
 * @since 4.0.0.51
 */
public record SignInUserSummaryRow(
        Long userId,
        Integer signInDays,
        Integer totalPoints,
        Integer maxStreak,
        LocalDate lastSignInDate,
        Integer currentStreak
) {
}
