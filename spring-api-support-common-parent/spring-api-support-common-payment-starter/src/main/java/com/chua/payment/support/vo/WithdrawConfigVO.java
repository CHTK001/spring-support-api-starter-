package com.chua.payment.support.vo;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 当前账户提现配置视图。
 *
 * <p>供用户端渲染提现入口使用：模式决定是否提供「全部提现」快捷，限额供前端提前提示，
 * 可提现额度已扣除券抵扣冻结部分。</p>
 *
 * @param mode               提现模式：CUSTOM / FULL / BOTH
 * @param singleLimit        生效单笔上限（商户优先，未配置回落全局；0 或空表示不限制）
 * @param dailyLimit         生效日累计上限（同上）
 * @param availableBalance   可用余额
 * @param couponFrozenAmount 券抵扣冻结金额
 * @param withdrawableBalance 可提现余额（可用 - 券冻结，最小 0）
 * @author CH
 * @since 4.0.0.51
 */
public record WithdrawConfigVO(
        String mode,
        BigDecimal singleLimit,
        BigDecimal dailyLimit,
        BigDecimal availableBalance,
        BigDecimal couponFrozenAmount,
        BigDecimal withdrawableBalance) implements Serializable {

    private static final long serialVersionUID = 1L;
}
