package com.chua.starter.signin.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 签到配置审计实体：等级配置/积分规则变更的修改人与前后值。
 *
 * @since 4.0.0.42
 */
@Data
@TableName("sign_in_config_audit")
public class SignInConfigAudit {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作人用户ID（宿主鉴权解析，缺失时为空） */
    private Long operatorId;

    /** 操作人用户名/昵称 */
    private String operatorName;

    /** 动作：LEVEL_CONFIG / POINTS_RULE */
    private String action;

    /** 目标规则ID（积分规则时有值，等级配置时为空） */
    private Long targetId;

    private String beforeJson;
    private String afterJson;
    private LocalDateTime createTime;
}
