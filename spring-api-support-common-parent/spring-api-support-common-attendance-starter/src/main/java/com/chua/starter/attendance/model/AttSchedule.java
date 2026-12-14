package com.chua.starter.attendance.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 排班实体：逐用户逐日一条，可逐条调整，请假字段预留。
 *
 * @since 4.0.0.42
 */
@Data
@TableName("att_schedule")
public class AttSchedule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long ruleId;
    private LocalDate scheduleDate;
    private String shiftName;

    /** 当日应打卡次数（2 或 4） */
    private Integer checkinCount;

    /** 是否上班日：1上班 0休息/节假日跳过 */
    private Integer isWorkday;

    /** 请假类型预留：ANNUAL 年假 / SICK 病假等 */
    private String leaveType;

    /** 备注（请假说明等预留） */
    private String remark;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
