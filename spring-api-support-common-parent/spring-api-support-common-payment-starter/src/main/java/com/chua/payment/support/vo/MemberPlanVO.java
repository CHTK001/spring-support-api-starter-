package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员套餐视图对象
 *
 * @param id            主键ID
 * @param merchantId    适用商户ID（null=全部通用）
 * @param name          套餐名称
 * @param level         等级序号
 * @param description   套餐描述
 * @param monthPrice    月付价
 * @param yearPrice     年付价
 * @param durationDays  单次购买有效天数
 * @param discountRate  商品折扣率
 * @param scopeType     折扣适用范围：ALL / MERCHANT / PRODUCT
 * @param scopeIds      适用范围ID列表
 * @param channelTypes  支持折扣的渠道类型
 * @param benefits      权益清单（分号分隔）
 * @param sortNo        排序
 * @param recommended   是否推荐套餐
 * @param status        状态：ENABLED / DISABLED
 * @param remark        备注
 * @param createdAt     创建时间
 * @param updatedAt     更新时间
 * @author CH
 * @since 4.0.0
 */
public record MemberPlanVO(
        Long id,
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
        String remark,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
