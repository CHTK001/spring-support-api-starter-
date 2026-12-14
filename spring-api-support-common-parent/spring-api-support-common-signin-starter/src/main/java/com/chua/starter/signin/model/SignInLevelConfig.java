package com.chua.starter.signin.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 签到经验等级配置实体（键值配置）。
 *
 * <p>当前仅承载 {@code XP_ENABLED}（1=开启/0=关闭）；关闭时签到积分照常发放，
 * 仅隐藏等级展示并回落普通签到卡片。</p>
 *
 * @since 4.0.0.42
 */
@Data
@TableName("sign_in_level_config")
public class SignInLevelConfig {

    /**
     * 主键标识
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 配置键
     */
    private String configKey;

    /**
     * 配置值
     */
    private String configValue;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
