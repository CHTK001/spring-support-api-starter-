package com.chua.payment.support.vo;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 支付运行时快照。
 *
 * <p>供 {@code /actuator/payment} 读取，只包含计数与渠道分布，
 * <b>不含金额、单号与任何凭据</b>——该端点与健康端点同级，缺省是可匿名访问的运维面。</p>
 *
 * @param generatedAt  快照生成时间
 * @param businessDate 统计归属的自然日（今天）
 * @param channels     渠道维度
 * @param orders       订单维度
 * @param refunds      退款维度
 * @param notifications 回调通知维度
 * @param merchants    商户维度
 * @author CH
 * @since 4.0.0.51
 */
public record PaymentOpsSnapshot(
        LocalDateTime generatedAt,
        LocalDate businessDate,
        ChannelStats channels,
        OrderStats orders,
        RefundStats refunds,
        NotifyStats notifications,
        MerchantStats merchants) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 渠道统计。
     *
     * @param total           渠道配置总数（含停用）
     * @param enabled         已启用数量
     * @param enabledBySubType 已启用渠道按子类型分布（如 wallet / native / jsapi）
     */
    public record ChannelStats(long total, long enabled, Map<String, Long> enabledBySubType) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    /**
     * 订单统计。
     *
     * @param pending     待支付积压
     * @param paying      支付中积压
     * @param paidToday   今日支付成功数
     * @param failedToday 今日失败数
     */
    public record OrderStats(long pending, long paying, long paidToday, long failedToday) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    /**
     * 退款统计。
     *
     * @param processing    退款中积压
     * @param failed        退款失败数
     * @param refundedToday 今日退款成功数
     */
    public record RefundStats(long processing, long failed, long refundedToday) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    /**
     * 回调通知统计。
     *
     * @param receivedToday  今日收到的回调数
     * @param succeededToday 今日处理成功数
     * @param failedToday    今日处理失败数
     * @param inFlight       今日仍在处理中的回调（PENDING / PROCESSING）
     * @param pendingErrors  未解决的补偿记录（{@code pay_notify_error} 中未标记解决）
     */
    public record NotifyStats(long receivedToday, long succeededToday, long failedToday, long inFlight,
                              long pendingErrors) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    /**
     * 商户统计。
     *
     * @param total      商户总数
     * @param active     启用中的商户数
     * @param configured 已配置渠道的商户数
     */
    public record MerchantStats(long total, long active, long configured) implements Serializable {

        private static final long serialVersionUID = 1L;
    }
}
