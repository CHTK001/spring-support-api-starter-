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
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
