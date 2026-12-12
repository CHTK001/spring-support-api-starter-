package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 异步任务：扫描 / 检查 / 下载 / 删除的进度与结果快照。
 */
@Data
@TableName("sw_job")
public class SwJob {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String type;
    private String title;
    private String state;
    private Integer progress;
    private String unit;
    private Long totalSteps;
    private Long doneSteps;
    private String message;
    private String error;
    private String params;
    private String result;
    /** asynctask 任务标识（融合后执行底座的任务号，旧任务为空）。 */
    private String asyncTaskId;
    /** asynctask 链路标识（同一次提交的重试链共用）。 */
    private String asyncTraceId;
    /** 来源任务标识（重试链：首任务为空，重试任务指向被重试的原任务）。 */
    private Long retryOf;
    /** 重试轮次（从 1 开始，首任务为 1）。 */
    private Integer retryRound;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
