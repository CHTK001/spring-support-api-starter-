package com.chua.starter.attendance.dto;

import java.time.LocalDate;

/**
 * 排班单日调整入参（管理员端）。
 *
 * <p>字段为 null 表示不修改；请假类型与备注只预留透传，不在本模块做审批流。</p>
 *
 * @since 4.0.0.42
 */
public record AttScheduleUpdateRequest(
        String shiftName,
        Integer checkinCount,
        Integer isWorkday,
        String leaveType,
        String remark,
        LocalDate scheduleDate
) {
    public AttScheduleUpdateRequest(String shiftName, Integer checkinCount, Integer isWorkday, String leaveType, String remark) {
        this(shiftName, checkinCount, isWorkday, leaveType, remark, null);
    }
}
