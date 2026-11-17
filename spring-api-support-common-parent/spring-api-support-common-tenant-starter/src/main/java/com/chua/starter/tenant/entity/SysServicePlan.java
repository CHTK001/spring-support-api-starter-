package com.chua.starter.tenant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.common.support.base.validator.group.AddGroup;
import com.chua.common.support.base.validator.group.UpdateGroup;
import com.chua.starter.mybatis.pojo.SysBase;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 服务价格规格实体。
 *
 * <p>一个服务可以按不同时长卖不同价格：月付、季付、年付各自一条规格，
 * 因此价格不落在 {@link SysService} 上，而落在本表。租户订阅时记录所选规格，
 * 并把规格名与价格快照进 {@code sys_tenant_service}，之后调整规格价不影响已售订阅。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@ApiModel(description = "服务价格规格")
@Schema(description = "服务价格规格")
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "sys_service_plan")
public class SysServicePlan extends SysBase {

    /**
     * 规格标识
     */
    @TableId(value = "sys_service_plan_id", type = IdType.AUTO)
    @ApiModelProperty(value = "规格ID")
    @Schema(description = "规格ID")
    @NotNull(message = "规格ID不能为空", groups = {UpdateGroup.class})
    private Integer sysServicePlanId;

    /**
     * 所属服务标识
     */
    @TableField(value = "sys_service_id")
    @ApiModelProperty(value = "服务ID")
    @Schema(description = "所属服务ID")
    @NotNull(message = "服务ID不能为空", groups = {AddGroup.class, UpdateGroup.class})
    private Integer sysServiceId;

    /**
     * 规格名称，如月付、季付、年付
     */
    @TableField(value = "sys_service_plan_name")
    @ApiModelProperty(value = "规格名称")
    @Schema(description = "规格名称: 如月付/季付/年付")
    @NotBlank(message = "规格名称不能为空", groups = {AddGroup.class, UpdateGroup.class})
    private String sysServicePlanName;

    /**
     * 周期单位：DAY / MONTH / YEAR
     */
    @TableField(value = "sys_service_plan_unit")
    @ApiModelProperty(value = "周期单位")
    @Schema(description = "周期单位: DAY/MONTH/YEAR")
    @NotBlank(message = "周期单位不能为空", groups = {AddGroup.class, UpdateGroup.class})
    private String sysServicePlanUnit;

    /**
     * 周期数量，与单位组合成有效时长
     */
    @TableField(value = "sys_service_plan_quantity")
    @ApiModelProperty(value = "周期数量")
    @Schema(description = "周期数量: 与单位组合为有效时长，如 1 年、3 个月")
    private Integer sysServicePlanQuantity;

    /**
     * 售价
     */
    @TableField(value = "sys_service_plan_price")
    @ApiModelProperty(value = "售价")
    @Schema(description = "售价")
    private BigDecimal sysServicePlanPrice;

    /**
     * 划线价，为空表示不展示
     */
    @TableField(value = "sys_service_plan_origin_price")
    @ApiModelProperty(value = "划线价")
    @Schema(description = "划线价: 为空表示不展示")
    private BigDecimal sysServicePlanOriginPrice;

    /**
     * 状态：0 启用、1 停售
     */
    @TableField(value = "sys_service_plan_status")
    @ApiModelProperty(value = "状态")
    @Schema(description = "状态: 0-启用, 1-停售")
    private Integer sysServicePlanStatus;

    /**
     * 排序
     */
    @TableField(value = "sys_service_plan_sort")
    @ApiModelProperty(value = "排序")
    @Schema(description = "排序")
    private Integer sysServicePlanSort;

    /**
     * 删除标记：0 未删除、1 已删除
     */
    @TableField(value = "sys_service_plan_delete")
    @TableLogic(value = "0", delval = "1")
    @ApiModelProperty(value = "删除标记")
    @Schema(description = "删除标记: 0-未删除, 1-已删除")
    private Integer sysServicePlanDelete;

    /**
     * 按本规格推算的到期日（非数据库字段）。
     *
     * <p>只在下单录入与前端预览时使用：从 {@code max(今天, 当前到期日)} 起算，
     * 续费因此是「叠加」而不是「覆盖」，提前续费不会损失剩余时长。</p>
     *
     * @param currentExpire 现有到期日，可为 null 表示新开通
     * @return 推算出的到期日
     */
    public LocalDate resolveExpireDate(LocalDate currentExpire) {
        LocalDate base = LocalDate.now();
        if (currentExpire != null && currentExpire.isAfter(base)) {
            base = currentExpire;
        }
        int quantity = sysServicePlanQuantity == null || sysServicePlanQuantity <= 0
                ? 1
                : sysServicePlanQuantity;
        String unit = sysServicePlanUnit == null ? "MONTH" : sysServicePlanUnit.trim().toUpperCase();
        return switch (unit) {
            case "DAY" -> base.plusDays(quantity);
            case "YEAR" -> base.plusYears(quantity);
            default -> base.plusMonths(quantity);
        };
    }
}
