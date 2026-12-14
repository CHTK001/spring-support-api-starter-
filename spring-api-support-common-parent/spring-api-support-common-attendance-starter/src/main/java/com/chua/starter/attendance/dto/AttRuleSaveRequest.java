package com.chua.starter.attendance.dto;

import java.math.BigDecimal;

/**
 * 打卡规则保存入参（管理员端）。
 *
 * <p>{@code checkinCount} 只允许 2 或 4；四次打卡时四个窗口必填。
 * 区域开启时中心点与辐射范围必填。</p>
 *
 * @since 4.0.0.42
 */
public record AttRuleSaveRequest(
        String ruleName,
        Integer checkinCount,
        String window1Start,
        String window1End,
        String window2Start,
        String window2End,
        String window3Start,
        String window3End,
        String window4Start,
        String window4End,
        Integer locationEnabled,
        BigDecimal centerLat,
        BigDecimal centerLng,
        Integer radiusMeters,
        Integer skipHoliday,
        Integer autoSchedule,
        Integer status
) {
}
