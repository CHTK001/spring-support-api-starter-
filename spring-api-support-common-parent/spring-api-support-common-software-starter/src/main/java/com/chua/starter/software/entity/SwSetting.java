package com.chua.starter.software.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 软件配置项：键、值与类型（配置定义由 {@code SoftwareSettingService} 维护）。
 */
@Data
@TableName("sw_setting")
public class SwSetting {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String configKey;
    private String configValue;
    private String valueType;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
