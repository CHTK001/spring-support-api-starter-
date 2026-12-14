package com.chua.starter.attendance.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 今日打卡状态。
 *
 * @param userId 用户标识
 * @param ruleId 命中规则标识，无可用规则时为 null
 * @param workdayRequired 今日是否需要打卡（排班上班日且非节假日跳过）
 * @param holidaySkip 是否因节假日跳过
 * @param checkinCount 今日应打卡次数
 * @param checkedSlots 已打卡窗口序号
 * @param nextSlot 下一窗口序号；全部打完为 null
 * @param nextWindowStart 下一窗口开始时间（HH:mm）；无可用窗口时为 null
 * @param records 今日打卡记录
 *
 * @since 4.0.0.42
 */
public record AttTodayDTO(
        Long userId,
        Long ruleId,
        boolean workdayRequired,
        boolean holidaySkip,
        int checkinCount,
        List<Integer> checkedSlots,
        Integer nextSlot,
        String nextWindowStart,
        List<AttRecordDTO> records
) {
    public AttTodayDTO {
        checkedSlots = checkedSlots == null ? List.of() : List.copyOf(checkedSlots);
        records = records == null ? List.of() : List.copyOf(records);
    }

    /** 便捷构造：显式字段组装用 */
    public static AttTodayDTO of(Long userId, Long ruleId, boolean workdayRequired, boolean holidaySkip,
                                 int checkinCount, List<Integer> checkedSlots, Integer nextSlot,
                                 String nextWindowStart, List<AttRecordDTO> records) {
        return new AttTodayDTO(userId, ruleId, workdayRequired, holidaySkip, checkinCount,
                checkedSlots, nextSlot, nextWindowStart, records);
    }

    /** 兼容内部只读时间出口（今日日期由调用方传入时校验用） */
    public LocalDate today() {
        return records.isEmpty() ? null : records.get(0).checkinDate();
    }

    public LocalDateTime firstCheckinTime() {
        return records.isEmpty() ? null : records.get(0).checkinTime();
    }
}
