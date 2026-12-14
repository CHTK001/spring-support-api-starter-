package com.chua.starter.attendance.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 打卡规则实体。
 *
 * <p>每日打卡次数只允许 2 或 4；四次打卡时四个时间窗必填，
 * 窗口外打卡按最邻近未打窗口归属并标记异常，超出允许偏差直接拒绝。</p>
 *
 * @since 4.0.0.42
 */
@Data
@TableName("att_rule")
public class AttRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 每日打卡次数：2 或 4 */
    private Integer checkinCount;

    private String window1Start;
    private String window1End;
    private String window2Start;
    private String window2End;
    private String window3Start;
    private String window3End;
    private String window4Start;
    private String window4End;

    /** 是否开启区域打卡：1开启 0关闭 */
    private Integer locationEnabled;

    private BigDecimal centerLat;
    private BigDecimal centerLng;

    /** 辐射范围（米） */
    private Integer radiusMeters;

    /** 是否自动跳过节假日：1跳过 0不跳过 */
    private Integer skipHoliday;

    /** 是否按排班自动生成每日记录：1生成 0不生成 */
    private Integer autoSchedule;

    /** 状态：1启用 0禁用 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
