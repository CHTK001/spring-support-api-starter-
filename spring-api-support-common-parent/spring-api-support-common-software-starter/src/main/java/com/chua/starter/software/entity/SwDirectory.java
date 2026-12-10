package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 软件资源目录：安装包所在路径、递归开关与最近扫描信息。
 */
@Data
@TableName("sw_directory")
public class SwDirectory {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String path;
    @TableField("`recursive`")
    private Boolean recursive;
    private Integer enabled;
    private String note;
    private LocalDateTime lastScanAt;
    private Integer fileCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
