package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 软件版本：下载地址、文件元信息与本地备份状态。
 *
 * <p>{@code softwareName / platform / architecture} 是列表回填字段，不落库。</p>
 */
@Data
@TableName("sw_version")
public class SwVersion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long softwareId;
    private String version;
    private String tag;
    private String downloadUrl;
    private String fileName;
    private Long sizeBytes;
    private String sha256;
    private String publishedAt;
    private Boolean prerelease;
    private Integer downloaded;
    private String filePath;
    private String source;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableField(exist = false)
    private String softwareName;
    @TableField(exist = false)
    private String platform;
    @TableField(exist = false)
    private String architecture;
}
