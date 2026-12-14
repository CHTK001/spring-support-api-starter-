package com.chua.starter.signin.dto;

/**
 * 用户签到经验等级快照。
 *
 * <p>经验（XP）不设独立流水：直接使用 {@code sign_in_record.points} 的累计值。
 * {@code enabled=false} 表示管理员关闭经验等级展示，积分仍照常发放给签到记录。</p>
 *
 * @param userId 用户标识
 * @param enabled 经验等级是否开启
 * @param level 当前等级序号（未开启时为 1）
 * @param title 当前等级称号
 * @param xp 累计经验（= 累计签到积分）
 * @param levelStartXp 当前等级门槛
 * @param nextLevelXp 下一等级门槛；已达最高等级时为 null
 * @param nextTitle 下一等级称号；已达最高等级时为 null
 * @param progress 当前等级内进度百分比 0~100
 * @param maxLevel 是否已达最高启用等级
 * @param signInXp 次次签到可获得的基础经验（DAILY_SIGN）
 * @param nextStreakDays 下一连续奖励里程碑天数（3/7/30）；无可用里程碑时为 null
 * @param nextStreakPoints 下一连续奖励积分；无可用里程碑时为 null
 * @param daysToNextStreak 距下一里程碑还需连续签到天数；无可用里程碑时为 null
 * @param daysToNextLevel 按每日基础经验估算升至下一等级所需签到天数；最高等级或基础经验为 0 时为 null
 *
 * @since 4.0.0.42
 */
public record SignInLevelDTO(
        Long userId,
        boolean enabled,
        int level,
        String title,
        int xp,
        int levelStartXp,
        Integer nextLevelXp,
        String nextTitle,
        int progress,
        boolean maxLevel,
        int signInXp,
        Integer nextStreakDays,
        Integer nextStreakPoints,
        Integer daysToNextStreak,
        Integer daysToNextLevel
) {
    /**
     * 兼容旧构造：里程碑字段全部为空。
     */
    public SignInLevelDTO(Long userId, boolean enabled, int level, String title, int xp,
                          int levelStartXp, Integer nextLevelXp, String nextTitle,
                          int progress, boolean maxLevel, int signInXp) {
        this(userId, enabled, level, title, xp, levelStartXp, nextLevelXp, nextTitle,
                progress, maxLevel, signInXp, null, null, null, null);
    }
}
