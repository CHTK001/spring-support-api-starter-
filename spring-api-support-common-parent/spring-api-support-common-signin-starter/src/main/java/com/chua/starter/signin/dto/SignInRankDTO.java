package com.chua.starter.signin.dto;

/**
 * 周期签到排行榜行（7 日 / 30 日）。
 *
 * <p>窗口内积分与天数由 {@code sign_in_record} 按日期范围聚合；
 * 名称与等级在服务层按管理员汇总同一口径补齐，{@code rank} 从 1 开始按积分降序编号。</p>
 *
 * @param rank 排名，从 1 开始
 * @param userId 用户标识
 * @param displayName 展示名称；宿主未装配用户查询时为 null
 * @param level 当前等级序号；经验关闭时为 null
 * @param levelTitle 当前等级称号；经验关闭时为 null
 * @param signInDays 窗口内签到天数
 * @param periodPoints 窗口内积分
 * @param totalPoints 累计总积分
 * @param currentStreak 当前连续签到天数
 *
 * @since 4.0.0.42
 */
public record SignInRankDTO(
        Integer rank,
        Long userId,
        String displayName,
        Integer level,
        String levelTitle,
        Integer signInDays,
        Integer periodPoints,
        Integer totalPoints,
        Integer currentStreak
) {
    /**
     * Mapper 原始聚合构造（SQL 只选 5 列）：rank/名称/等级待服务层补齐。
     */
    public SignInRankDTO(Long userId, Integer signInDays, Integer periodPoints, Integer totalPoints, Integer currentStreak) {
        this(null, userId, null, null, null, signInDays, periodPoints, totalPoints, currentStreak);
    }
}
