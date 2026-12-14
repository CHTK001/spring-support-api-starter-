package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户会员实体类（同一用户同一套餐一行，未过期续期直接叠加到期时间）
 *
 * @author CH
 * @since 4.0.0
 */
@Data
@TableName("pay_member_user")
public class MemberUser {

    /**
     * 主键ID
     */
    @TableId(value = "pay_member_user_id", type = IdType.AUTO)
    private Long id;

    /**
     * 当前套餐ID
     */
    @TableField("pay_member_user_plan_id")
    private Long planId;

    /**
     * 归属商户ID
     */
    @TableField("pay_member_user_merchant_id")
    private Long merchantId;

    /**
     * 用户ID
     */
    @TableField("pay_member_user_user_id")
    private Long userId;

    /**
     * 状态：ACTIVE-有效 / EXPIRED-已过期 / CANCELLED-已取消
     */
    @TableField("pay_member_user_status")
    private String status;

    /**
     * 生效开始
     */
    @TableField("pay_member_user_start_at")
    private LocalDateTime startAt;

    /**
     * 到期时刻（时间轮按此时刻置已过期）
     */
    @TableField("pay_member_user_expire_at")
    private LocalDateTime expireAt;

    /**
     * 最近开通订单号
     */
    @TableField(value = "pay_member_user_open_order_no", updateStrategy = FieldStrategy.ALWAYS)
    private String openOrderNo;

    /**
     * 创建时间
     */
    @TableField(value = "pay_member_user_created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(value = "pay_member_user_updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
