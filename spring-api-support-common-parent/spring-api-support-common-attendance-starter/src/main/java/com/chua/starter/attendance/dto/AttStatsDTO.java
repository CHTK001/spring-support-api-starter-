package com.chua.starter.attendance.dto;

/**
 * 打卡统计行（管理员端）。
 *
 * <p>应打卡次数按排班上班日 × 每日次数累计；实打卡取窗口内记录数；
 * 缺卡 = 应打 − 实打（不小于 0）。节假日跳过日不计入应打。</p>
 *
 * @since 4.0.0.42
 */
public record AttStatsDTO(
        Long userId,
        String displayName,
        Integer level,
        String levelTitle,
        Integer expectedCount,
        Integer actualCount,
        Integer missingCount,
        Integer workdayCount,
        Integer holidaySkipCount,
        Integer leaveCount
) {
}
