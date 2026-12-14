package com.chua.payment.support.vo;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户会员视图对象
 *
 * @param id            主键ID
 * @param planId        套餐ID
 * @param planName      套餐名称（后端补名，缺失为 null）
 * @param merchantId    归属商户ID
 * @param userId        用户ID
 * @param status        状态：ACTIVE / EXPIRED / CANCELLED
 * @param startAt       生效开始
 * @param expireAt      到期时刻
 * @param active        当前是否有效（状态为 ACTIVE 且到期时刻晚于当前时刻）
 * @param openOrderNo   最近开通订单号
 * @param createdAt     创建时间
 * @param updatedAt     更新时间
 * @author CH
 * @since 4.0.0
 */
public record MemberUserVO(
        Long id,
        Long planId,
        String planName,
        Long merchantId,
        Long userId,
        String status,
        LocalDateTime startAt,
        LocalDateTime expireAt,
        Boolean active,
        String openOrderNo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) implements Serializable {

    private static final long serialVersionUID = 1L;
}
