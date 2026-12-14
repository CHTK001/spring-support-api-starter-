package com.chua.starter.attendance.dto;

import java.time.LocalDate;

/**
 * 排班行视图（逐用户逐日一条）。
 *
 * @since 4.0.0.42
 */
public record AttScheduleDTO(
        Long id,
        Long userId,
        Long ruleId,
        LocalDate scheduleDate,
        String shiftName,
        Integer checkinCount,
        Integer isWorkday,
        String leaveType,
        String remark
) {
}
