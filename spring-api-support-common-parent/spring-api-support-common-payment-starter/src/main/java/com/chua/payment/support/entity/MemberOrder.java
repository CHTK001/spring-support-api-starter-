package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员开通订单实体类（独立于普通支付订单，支付成功后开通/续期）
 *
 * @author CH
 * @since 4.0.0
 */
@Data
@TableName("pay_member_order")
public class MemberOrder {

    /**
     * 主键ID
     */
    @TableId(value = "pay_member_order_id", type = IdType.AUTO)
    private Long id;

    /**
     * 开通订单号（MO 前缀）
     */
    @TableField("pay_member_order_order_no")
    private String orderNo;

    /**
     * 套餐ID
     */
    @TableField("pay_member_order_plan_id")
    private Long planId;

    /**
     * 套餐名称快照
     */
    @TableField("pay_member_order_plan_name")
    private String planName;

    /**
     * 商户ID
     */
    @TableField("pay_member_order_merchant_id")
    private Long merchantId;

    /**
     * 用户ID
     */
    @TableField("pay_member_order_user_id")
    private Long userId;

    /**
     * 计费周期：MONTH-月付 / YEAR-年付
     */
    @TableField("pay_member_order_billing_cycle")
    private String billingCycle;

    /**
     * 应付金额（元）
     */
    @TableField("pay_member_order_amount")
    private BigDecimal amount;

    /**
     * 实付金额
     */
    @TableField(value = "pay_member_order_paid_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal paidAmount;

    /**
     * 币种
     */
    @TableField("pay_member_order_currency")
    private String currency;

    /**
     * 状态：PENDING-待支付 / PAID-已开通 / CANCELLED-已取消 / FAILED-失败
     */
    @TableField("pay_member_order_status")
    private String status;

    /**
     * 支付渠道类型
     */
    @TableField(value = "pay_member_order_pay_channel_type", updateStrategy = FieldStrategy.ALWAYS)
    private String payChannelType;

    /**
     * 关联支付订单号（pay_order.order_no）
     */
    @TableField(value = "pay_member_order_pay_order_no", updateStrategy = FieldStrategy.ALWAYS)
    private String payOrderNo;

    /**
     * 第三方支付单号
     */
    @TableField(value = "pay_member_order_third_party_no", updateStrategy = FieldStrategy.ALWAYS)
    private String thirdPartyNo;

    /**
     * 本次生效开始快照
     */
    @TableField(value = "pay_member_order_effect_start_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime effectStartAt;

    /**
     * 本次到期时刻快照
     */
    @TableField(value = "pay_member_order_effect_expire_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime effectExpireAt;

    /**
     * 备注
     */
    @TableField(value = "pay_member_order_remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /**
     * 逻辑删除
     */
    @TableField("pay_member_order_deleted")
    private Integer deleted;

    /**
     * 创建时间
     */
    @TableField(value = "pay_member_order_created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(value = "pay_member_order_updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
