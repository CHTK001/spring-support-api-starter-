package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 软件提供商：下载模板、名称/文件匹配规则、版本来源与官网图标。
 */
@Data
@TableName("sw_provider")
public class SwProvider {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String aliases;
    private String namePatterns;
    private String filePatterns;
    private String officialSite;
    private String releasePage;
    private String githubRepo;
    private String downloadUrl;
    private String versionIndex;
    private String format;
    private String platform;
    private String architecture;
    private String vendor;
    private String region;
    private String category;
    /** 提供商类型：software 单软件 / suite 软件集（厂商套件或软件聚合站，如 360软件宝库） */
    private String providerType;
    private String logoUrl;
    private String note;
    private Boolean builtin;
    private Integer enabled;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
