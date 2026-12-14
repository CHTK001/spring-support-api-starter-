package com.chua.starter.attendance.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 打卡记录实体：每用户每天每窗口一条，唯一键防重复。
 *
 * @since 4.0.0.42
 */
@Data
@TableName("att_record")
public class AttRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long ruleId;
    private Long scheduleId;
    private LocalDate checkinDate;

    /** 当日第几次打卡，从 1 开始 */
    private Integer slotNo;

    private LocalDateTime checkinTime;
    private BigDecimal lat;
    private BigDecimal lng;

    /** 距中心点距离（米），未开启区域时为空 */
    private Integer distanceMeters;

    /** 状态：1正常 0异常（字段预留） */
    private Integer status;

    /** 来源：USER 用户打卡 / SCHEDULE 排班生成 */
    private String source;

    private LocalDateTime createTime;
}
