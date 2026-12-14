package com.chua.starter.attendance.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 单次打卡结果。
 *
 * @param recordId 打卡记录标识
 * @param userId 用户标识
 * @param ruleId 命中规则标识
 * @param slotNo 当日第几次打卡
 * @param checkinDate 打卡日期
 * @param checkinTime 打卡时间
 * @param alreadyCheckedIn 是否重复提交命中已有记录（幂等）
 * @param distanceMeters 距中心点距离（米），未开启区域时为 null
 *
 * @since 4.0.0.42
 */
public record AttRecordDTO(
        Long recordId,
        Long userId,
        Long ruleId,
        Integer slotNo,
        LocalDate checkinDate,
        LocalDateTime checkinTime,
        boolean alreadyCheckedIn,
        Integer distanceMeters
) {
}
