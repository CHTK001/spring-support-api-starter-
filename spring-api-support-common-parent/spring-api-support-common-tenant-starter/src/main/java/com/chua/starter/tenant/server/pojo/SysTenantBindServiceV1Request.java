package com.chua.starter.tenant.server.pojo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 租户绑定服务请求
 *
 * @since 2024/12/06
 * @author CH
 */
@ApiModel(description = "租户绑定服务请求")
@Schema(description = "租户绑定服务请求")
public record SysTenantBindServiceV1Request(
        /**
         * 租户标识
         */
        @ApiModelProperty(value = "租户ID", required = true)
        @Schema(description = "租户ID", requiredMode = Schema.RequiredMode.REQUIRED)
        /**
         * systenantid
         */
        String sysTenantId,
        /**
         * 服务绑定项列表
         */
        @ApiModelProperty(value = "服务绑定项列表")
        @Schema(description = "服务绑定项列表")
        /**
         * 服务binditems
         */
        List<ServiceBindItem> serviceBindItems
) {

    /**
     * 服务绑定项
     * @author CH
     * @since 4.0.0
     */
    @ApiModel(description = "服务绑定项")
    @Schema(description = "服务绑定项")
    public record ServiceBindItem(
            /**
             * 服务标识
             */
            @ApiModelProperty(value = "服务ID", required = true)
            @Schema(description = "服务ID", requiredMode = Schema.RequiredMode.REQUIRED)
            /**
             * SYS服务标识
             */
            Integer sysServiceId,
            /**
             * 到期时间
             */
            @ApiModelProperty(value = "到期时间")
            @Schema(description = "到期时间")
            /**
             * 是否有效时间
             */
            LocalDate validTime,
            /**
             * 订阅规格标识。传了规格而没传到期时间时，后端按规格周期推算到期日。
             */
            @ApiModelProperty(value = "订阅规格ID")
            @Schema(description = "订阅规格ID: 传了规格且 validTime 为空时按规格周期推算到期日")
            Integer sysServicePlanId,
            /**
             * 实收金额（线下收款记账）
             */
            @ApiModelProperty(value = "实收金额")
            @Schema(description = "实收金额")
            BigDecimal payAmount,
            /**
             * 收款方式，默认 OFFLINE
             */
            @ApiModelProperty(value = "收款方式")
            @Schema(description = "收款方式: OFFLINE(默认)/ONLINE/FREE")
            String payChannel,
            /**
             * 收款备注
             */
            @ApiModelProperty(value = "收款备注")
            @Schema(description = "收款备注: 流水号/发票号等")
            String payRemark
    ) {
    }
}
