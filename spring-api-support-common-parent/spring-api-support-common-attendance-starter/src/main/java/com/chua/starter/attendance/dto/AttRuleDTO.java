package com.chua.starter.attendance.dto;

import java.math.BigDecimal;

/**
 * 打卡规则视图（管理员端）。
 *
 * @since 4.0.0.42
 */
public record AttRuleDTO(
        Long id,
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
