package com.chua.payment.support.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 会员套餐创建/更新数据传输对象
 *
 * @param merchantId    适用商户ID（null=全部商户通用）
 * @param name          套餐名称
 * @param level         等级序号
 * @param description   套餐描述
 * @param monthPrice    月付价（元，必填大于0）
 * @param yearPrice     年付价（元，0/null=不提供年付）
 * @param durationDays  单次购买有效天数
 * @param discountRate  商品折扣率（0~1，1=无折扣）
 * @param scopeType     折扣适用范围：ALL / MERCHANT / PRODUCT
 * @param scopeIds      适用范围ID列表（逗号分隔）
 * @param channelTypes  支持折扣的渠道类型逗号分隔（空=全部）
 * @param benefits      权益清单（分号分隔）
 * @param sortNo        排序
 * @param recommended   是否推荐套餐
 * @param status        状态：ENABLED / DISABLED
 * @param remark        备注
 * @author CH
 * @since 4.0.0
 */
public record MemberPlanDTO(
        Long merchantId,
        String name,
        Integer level,
        String description,
        BigDecimal monthPrice,
        BigDecimal yearPrice,
        Integer durationDays,
        BigDecimal discountRate,
        String scopeType,
        String scopeIds,
        String channelTypes,
        String benefits,
        Integer sortNo,
        Boolean recommended,
        String status,
        String remark
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
