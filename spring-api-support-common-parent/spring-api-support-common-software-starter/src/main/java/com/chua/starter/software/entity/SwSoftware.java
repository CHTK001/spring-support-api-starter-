package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 软件清单行：扫描收录的软件、平台/架构/标签与最新版本。
 */
@Data
@TableName("sw_software")
public class SwSoftware {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String displayName;
    private Long providerId;
    private String platform;
    private String architecture;
    private String tags;
    private String latestVersion;
    private Integer fileCount;
    private String note;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
