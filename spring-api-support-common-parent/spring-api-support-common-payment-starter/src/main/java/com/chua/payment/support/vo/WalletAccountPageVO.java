package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包账户分页视图对象。
 *
 * <p>在基础账户字段之外补充展示所需派生值：商户名称、优惠券冻结金额与可提现余额
 * （= 可用余额 − 优惠券冻结，最低 0）。用户名称由宿主用户契约补齐，缺失时由前端
 * 显示「用户信息不可用」，不回退裸 ID。</p>
 *
 * @param id                  标识
 * @param merchantId          商户标识
 * @param merchantName        商户名称
 * @param userId              用户标识
 * @param userName            用户名称（可为空）
 * @param availableBalance    可用余额
 * @param frozenBalance       提现冻结余额
 * @param couponFrozenAmount  优惠券冻结金额
 * @param withdrawableBalance 可提现余额
 * @param status              状态
 * @param lastTradeTime       最近消费时间（可为空，前端回落更新时间）
 * @param createdAt           创建时间
 * @param updatedAt           更新时间
 * @author CH
 * @since 4.0.0.51
 */
public record WalletAccountPageVO(
        Long id,
        Long merchantId,
        String merchantName,
        Long userId,
        String userName,
        BigDecimal availableBalance,
        BigDecimal frozenBalance,
        BigDecimal couponFrozenAmount,
        BigDecimal withdrawableBalance,
        Integer status,
        LocalDateTime lastTradeTime,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) implements Serializable {

    private static final long serialVersionUID = 1L;
}
