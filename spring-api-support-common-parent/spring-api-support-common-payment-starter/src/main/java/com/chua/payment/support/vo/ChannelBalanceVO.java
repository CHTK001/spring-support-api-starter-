package com.chua.payment.support.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 渠道商户资金账户余额（只读查询结果）。
 *
 * <p>这是第三方渠道（微信支付 / 支付宝）商户账户里的余额，用于管理后台核对渠道侧资金；
 * 与站内钱包余额（{@code WalletAccount}）不是一回事，查询不改动任何账务。</p>
 *
 * <p>三分语义：{@code supported=false} 表示该渠道未开通余额查询能力（能力缺失，不是失败）；
 * {@code supported=true & success=false} 表示能力具备但本次查询失败，{@code message} 给可读原因；
 * {@code success=true} 时金额字段至少一个非空。</p>
 *
 * @param channelId      渠道标识
 * @param channelType    渠道类型（WECHAT / ALIPAY …）
 * @param channelSubType 渠道子类型
 * @param supported      该渠道是否具备余额查询能力
 * @param success        本次查询是否成功
 * @param currency       币种（ISO 4217，渠道未回时为空）
 * @param available      可用余额（元）
 * @param frozen         冻结 / 不可用余额（元）
 * @param total          合计（元）
 * @param message        可读结论或失败原因（不含密钥原文）
 * @param checkedAt      查询时间
 * @author CH
 * @since 4.0.0.51
 */
public record ChannelBalanceVO(
        Long channelId,
        String channelType,
        String channelSubType,
        boolean supported,
        boolean success,
        String currency,
        BigDecimal available,
        BigDecimal frozen,
        BigDecimal total,
        String message,
        LocalDateTime checkedAt) {
}
