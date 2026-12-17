package com.chua.starter.attendance.event;

import java.time.LocalDate;

/**
 * 打卡成功事件（事务提交后发布）。
 *
 * <p>只有真实写入的新记录才发布；幂等重放（{@code alreadyCheckedIn=true}）
 * 不发布，避免重复通知。</p>
 *
 * @param userId      用户标识
 * @param recordId    打卡记录标识
 * @param slotNo      第几次打卡（窗口序号）
 * @param checkinDate 打卡日期
 * @author CH
 * @since 4.0.0.51
 */
public record AttCheckinSuccessEvent(Long userId, Long recordId, Integer slotNo, LocalDate checkinDate) {
}
