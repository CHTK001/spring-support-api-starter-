package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 生效的提现限额（商户优先，商户未配置时回落全局配置）。
 *
 * <p>{@code null} 或 {@code <=0} 表示该项不限制。</p>
 *
 * @param singleLimit 单笔上限
 * @param dailyLimit  日累计上限
 * @author CH
 * @since 4.0.0.51
 */
public record WithdrawLimits(BigDecimal singleLimit, BigDecimal dailyLimit) implements Serializable {

    private static final long serialVersionUID = 1L;
}
