package com.chua.starter.attendance.dto;

import java.util.List;

/**
 * 今日打卡窗口明细（管理员/用户端共用）。
 *
 * <p>状态由服务端按当前时间与已打记录计算，前端只展示不重算：
 * {@code DONE} 已打、{@code OPEN} 当前可打、{@code UPCOMING} 未开始、{@code MISSED} 已过窗未打。</p>
 *
 * @param slotNo 窗口序号（从 1 开始）
 * @param startTime 窗口开始 HH:mm
 * @param endTime 窗口结束 HH:mm
 * @param status 窗口状态：DONE/OPEN/UPCOMING/MISSED
 * @param locationRequired 该窗口是否需要位置（规则开启区域时为 true）
 * @param recordId 已打卡记录标识，未打时为 null
 *
 * @since 4.0.0.42
 */
public record AttWindowDTO(
        Integer slotNo,
        String startTime,
        String endTime,
        String status,
        boolean locationRequired,
        Long recordId
) {
    public AttWindowDTO {
        status = status == null ? "UPCOMING" : status;
    }

    /** 兼容构造：仅序号与起止时间 */
    public AttWindowDTO(Integer slotNo, String startTime, String endTime) {
        this(slotNo, startTime, endTime, "UPCOMING", false, null);
    }

    /** 窗口列表不可变拷贝 */
    public static List<AttWindowDTO> copyOf(List<AttWindowDTO> windows) {
        return windows == null ? List.of() : List.copyOf(windows);
    }
}
