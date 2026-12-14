package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员套餐实体类
 *
 * @author CH
 * @since 4.0.0
 */
@Data
@TableName("pay_member_plan")
public class MemberPlan {

    /**
     * 主键ID
     */
    @TableId(value = "pay_member_plan_id", type = IdType.AUTO)
    private Long id;

    /**
     * 适用商户ID（null=全部商户通用）
     */
    @TableField("pay_member_plan_merchant_id")
    private Long merchantId;

    /**
     * 套餐名称
     */
    @TableField("pay_member_plan_name")
    private String name;

    /**
     * 等级序号（数值越大等级越高）
     */
    @TableField("pay_member_plan_level")
    private Integer level;

    /**
     * 套餐描述
     */
    @TableField("pay_member_plan_desc_text")
    private String description;

    /**
     * 月付价（元）
     */
    @TableField("pay_member_plan_month_price")
    private BigDecimal monthPrice;

    /**
     * 年付价（元，0=不提供年付）
     */
    @TableField("pay_member_plan_year_price")
    private BigDecimal yearPrice;

    /**
     * 单次购买有效天数
     */
    @TableField("pay_member_plan_duration_days")
    private Integer durationDays;

    /**
     * 商品折扣率（0.9=9折，1=无折扣）
     */
    @TableField("pay_member_plan_discount_rate")
    private BigDecimal discountRate;

    /**
     * 折扣适用范围：ALL-全部商品 / MERCHANT-指定商户 / PRODUCT-指定商品
     */
    @TableField("pay_member_plan_scope_type")
    private String scopeType;

    /**
     * 适用范围ID列表（逗号分隔，ALL 时忽略）
     */
    @TableField(value = "pay_member_plan_scope_ids", updateStrategy = FieldStrategy.ALWAYS)
    private String scopeIds;

    /**
     * 支持折扣的渠道类型逗号分隔（空=全部渠道）
     */
    @TableField(value = "pay_member_plan_channel_types", updateStrategy = FieldStrategy.ALWAYS)
    private String channelTypes;

    /**
     * 权益清单（分号分隔）
     */
    @TableField(value = "pay_member_plan_benefits", updateStrategy = FieldStrategy.ALWAYS)
    private String benefits;

    /**
     * 排序
     */
    @TableField("pay_member_plan_sort_no")
    private Integer sortNo;

    /**
     * 是否推荐套餐：1-是
     */
    @TableField("pay_member_plan_recommended")
    private Integer recommended;

    /**
     * 状态：ENABLED-启用 / DISABLED-停用
     */
    @TableField("pay_member_plan_status")
    private String status;

    /**
     * 备注
     */
    @TableField(value = "pay_member_plan_remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /**
     * 逻辑删除
     */
    @TableField("pay_member_plan_deleted")
    private Integer deleted;

    /**
     * 创建时间
     */
    @TableField(value = "pay_member_plan_created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(value = "pay_member_plan_updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
