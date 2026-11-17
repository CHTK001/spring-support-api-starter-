package com.chua.starter.tenant.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.chua.starter.mybatis.pojo.SysBase;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 租户 - 服务关联表
 *
 * @since 2024/12/06
 * @author CH
 */
@ApiModel(description = "租户 - 服务")
@Schema(description = "租户 - 服务")
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "sys_tenant_service")
public class SysTenantService extends SysBase {

    /**
     * 主键标识
     */
    @TableId(value = "sys_tenant_service_id", type = IdType.AUTO)
    @ApiModelProperty(value = "主键ID")
    @Schema(description = "主键ID")
    /**
     * systenant服务标识
    */
    private Integer sysTenantServiceId;

    /**
     * 租户标识
     */
    @TableField(value = "sys_tenant_id")
    @ApiModelProperty(value = "租户ID")
    @Schema(description = "租户ID")
    /**
     * systenantid
    */
    private String sysTenantId;

    /**
     * 服务标识
     */
    @TableField(value = "sys_service_id")
    @ApiModelProperty(value = "服务ID")
    @Schema(description = "服务ID")
    /**
     * SYS服务标识
    */
    private Integer sysServiceId;

    /**
     * 到期时间
     */
    @TableField(value = "sys_tenant_service_valid_time")
    @ApiModelProperty(value = "到期时间")
    @Schema(description = "到期时间")
    @JsonDeserialize(using = LocalDateDeserializer.class)
    @JsonSerialize(using = LocalDateSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd")
    /**
     * systenant服务是否有效时间
    */
    private LocalDate sysTenantServiceValidTime;

    /**
     * 订阅规格标识（下单时的 {@code sys_service_plan}）
     */
    @TableField(value = "sys_tenant_service_plan_id")
    @ApiModelProperty(value = "订阅规格ID")
    @Schema(description = "订阅规格ID")
    private Integer sysTenantServicePlanId;

    /**
     * 规格名称快照。改规格名不影响已售订阅的展示。
     */
    @TableField(value = "sys_tenant_service_plan_name")
    @ApiModelProperty(value = "规格名称快照")
    @Schema(description = "规格名称快照")
    private String sysTenantServicePlanName;

    /**
     * 规格价格快照。改价不影响已售订阅。
     */
    @TableField(value = "sys_tenant_service_price")
    @ApiModelProperty(value = "规格价格快照")
    @Schema(description = "规格价格快照")
    private BigDecimal sysTenantServicePrice;

    /**
     * 实收金额（线下收款金额，仅记账，不涉及支付渠道）
     */
    @TableField(value = "sys_tenant_service_pay_amount")
    @ApiModelProperty(value = "实收金额")
    @Schema(description = "实收金额")
    private BigDecimal sysTenantServicePayAmount;

    /**
     * 收款方式：OFFLINE 线下、ONLINE 线上（预留）、FREE 赠送
     */
    @TableField(value = "sys_tenant_service_pay_channel")
    @ApiModelProperty(value = "收款方式")
    @Schema(description = "收款方式: OFFLINE/ONLINE/FREE")
    private String sysTenantServicePayChannel;

    /**
     * 收款时间
     */
    @TableField(value = "sys_tenant_service_pay_time")
    @ApiModelProperty(value = "收款时间")
    @Schema(description = "收款时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime sysTenantServicePayTime;

    /**
     * 收款备注（流水号、发票号等）
     */
    @TableField(value = "sys_tenant_service_pay_remark")
    @ApiModelProperty(value = "收款备注")
    @Schema(description = "收款备注")
    private String sysTenantServicePayRemark;

    /**
     * 服务名称快照（非数据库字段）。
     *
     * <p>订阅列表要直接展示服务名，逐行回查 {@code sys_service} 会有 N+1；
     * 由 service 层一次批量填充。</p>
     */
    @TableField(exist = false)
    @ApiModelProperty(value = "服务名称")
    @Schema(description = "服务名称")
    private String sysServiceName;

    /**
     * 租户名称快照（非数据库字段），同理由 service 层批量填充
     */
    @TableField(exist = false)
    @ApiModelProperty(value = "租户名称")
    @Schema(description = "租户名称")
    private String sysTenantName;
}
