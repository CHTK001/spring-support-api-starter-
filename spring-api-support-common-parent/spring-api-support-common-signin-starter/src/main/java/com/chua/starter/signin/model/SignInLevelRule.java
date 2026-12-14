package com.chua.starter.signin.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 签到经验等级规则实体。
 *
 * <p>把累计签到积分（XP）换算成等级：启用规则按 {@code xpThreshold} 升序，
 * 用户 XP 命中的最高门槛即当前等级。等级规则与积分规则同属签到业务，不跨业务复用。</p>
 *
 * @since 4.0.0.42
 */
@Data
@TableName("sign_in_level_rule")
public class SignInLevelRule {

    /**
     * 主键标识
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 等级序号，从 1 开始
     */
    private Integer levelNo;

    /**
     * 进入该等级所需累计经验（XP=累计签到积分）
     */
    private Integer xpThreshold;

    /**
     * 等级称号
     */
    private String title;

    /**
     * 状态：1 启用 0 禁用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
