package com.chua.payment.support.endpoint;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.PaymentNotifyError;
import com.chua.payment.support.entity.PaymentNotifyLog;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.entity.PaymentRefundOrder;
import com.chua.payment.support.enums.ChannelStatus;
import com.chua.payment.support.enums.OrderState;
import com.chua.payment.support.enums.RefundOrderStatus;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.PaymentNotifyErrorMapper;
import com.chua.payment.support.mapper.PaymentNotifyLogMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.PaymentRefundOrderMapper;
import com.chua.payment.support.vo.PaymentOpsSnapshot;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.web.annotation.WebEndpoint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 支付运行时可观测端点（{@code /actuator/payment}）。
 *
 * <p>只读聚合订单积压、退款积压、回调处理与渠道/商户规模，供监控台与排障读取。
 * 全部用 {@code COUNT} 查询，不加载订单明细，<b>不返回金额、单号与凭据</b>。</p>
 *
 * <p>端点是否对外暴露由 {@code management.endpoints.web.exposure.include} 决定
 * （支付宿主为 {@code health,payment}）；未列入时该端点即使注册也不会映射。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@WebEndpoint(id = "payment")
public class PaymentOpsEndpoint {

    /**
     * 计入「今日支付成功」的订单状态（与首页统计口径一致）
     */
    private static final List<String> PAID_ORDER_STATES = List.of(
            OrderState.PAID.name(),
            OrderState.COMPLETED.name(),
            OrderState.REFUNDING.name(),
            OrderState.REFUNDED.name());

    /**
     * 回调处理中状态
     */
    private static final List<String> NOTIFY_IN_FLIGHT = List.of("PENDING", "PROCESSING");

    /**
     * 回调处理成功状态
     */
    private static final String NOTIFY_SUCCESS = "SUCCESS";

    /**
     * 回调处理失败状态
     */
    private static final String NOTIFY_FAILED = "FAILED";

    /**
     * 渠道子类型缺省分组名
     */
    private static final String UNKNOWN_SUB_TYPE = "unknown";

    private final MerchantChannelMapper merchantChannelMapper;
    private final MerchantMapper merchantMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final PaymentRefundOrderMapper paymentRefundOrderMapper;
    private final PaymentNotifyLogMapper paymentNotifyLogMapper;
    private final PaymentNotifyErrorMapper paymentNotifyErrorMapper;

    /**
     * 构造支付运行时可观测端点。
     *
     * @param merchantChannelMapper    商户渠道映射
     * @param merchantMapper           商户映射
     * @param paymentOrderMapper       支付订单映射
     * @param paymentRefundOrderMapper 退款单映射
     * @param paymentNotifyLogMapper   回调日志映射
     * @param paymentNotifyErrorMapper 回调补偿映射
     */
    public PaymentOpsEndpoint(MerchantChannelMapper merchantChannelMapper,
                              MerchantMapper merchantMapper,
                              PaymentOrderMapper paymentOrderMapper,
                              PaymentRefundOrderMapper paymentRefundOrderMapper,
                              PaymentNotifyLogMapper paymentNotifyLogMapper,
                              PaymentNotifyErrorMapper paymentNotifyErrorMapper) {
        this.merchantChannelMapper = merchantChannelMapper;
        this.merchantMapper = merchantMapper;
        this.paymentOrderMapper = paymentOrderMapper;
        this.paymentRefundOrderMapper = paymentRefundOrderMapper;
        this.paymentNotifyLogMapper = paymentNotifyLogMapper;
        this.paymentNotifyErrorMapper = paymentNotifyErrorMapper;
    }

    /**
     * 读取支付运行时快照。
     *
     * @return 支付运行时快照
     */
    @ReadOperation
    public PaymentOpsSnapshot snapshot() {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.atTime(LocalTime.MAX);
        return new PaymentOpsSnapshot(
                LocalDateTime.now(),
                today,
                channelStats(),
                orderStats(start, end),
                refundStats(start, end),
                notifyStats(start, end),
                merchantStats());
    }

    /**
     * 渠道规模与按子类型的启用分布。
     *
     * @return 渠道统计
     */
    private PaymentOpsSnapshot.ChannelStats channelStats() {
        List<MerchantChannel> channels = merchantChannelMapper.selectList(new LambdaQueryWrapper<MerchantChannel>()
                .select(MerchantChannel::getChannelType,
                        MerchantChannel::getChannelSubType,
                        MerchantChannel::getStatus));
        Integer enabledCode = ChannelStatus.ENABLED.getCode();
        Map<String, Long> enabledBySubType = channels.stream()
                .filter(item -> enabledCode.equals(item.getStatus()))
                .collect(Collectors.groupingBy(
                        item -> item.getChannelSubType() == null ? UNKNOWN_SUB_TYPE : item.getChannelSubType(),
                        LinkedHashMap::new,
                        Collectors.counting()));
        long enabled = enabledBySubType.values().stream().mapToLong(Long::longValue).sum();
        return new PaymentOpsSnapshot.ChannelStats(channels.size(), enabled, enabledBySubType);
    }

    /**
     * 订单积压与今日结果。
     *
     * @param start 当日开始
     * @param end   当日结束
     * @return 订单统计
     */
    private PaymentOpsSnapshot.OrderStats orderStats(LocalDateTime start, LocalDateTime end) {
        long pending = count(paymentOrderMapper.selectCount(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getStatus, OrderState.PENDING.name())));
        long paying = count(paymentOrderMapper.selectCount(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getStatus, OrderState.PAYING.name())));
        long paidToday = count(paymentOrderMapper.selectCount(new LambdaQueryWrapper<PaymentOrder>()
                .in(PaymentOrder::getStatus, PAID_ORDER_STATES)
                .ge(PaymentOrder::getPayTime, start)
                .le(PaymentOrder::getPayTime, end)));
        long failedToday = count(paymentOrderMapper.selectCount(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getStatus, OrderState.FAILED.name())
                .ge(PaymentOrder::getUpdatedAt, start)));
        return new PaymentOpsSnapshot.OrderStats(pending, paying, paidToday, failedToday);
    }

    /**
     * 退款积压与今日结果。
     *
     * @param start 当日开始
     * @param end   当日结束
     * @return 退款统计
     */
    private PaymentOpsSnapshot.RefundStats refundStats(LocalDateTime start, LocalDateTime end) {
        long processing = count(paymentRefundOrderMapper.selectCount(new LambdaQueryWrapper<PaymentRefundOrder>()
                .eq(PaymentRefundOrder::getStatus, RefundOrderStatus.PROCESSING.name())));
        long failed = count(paymentRefundOrderMapper.selectCount(new LambdaQueryWrapper<PaymentRefundOrder>()
                .eq(PaymentRefundOrder::getStatus, RefundOrderStatus.FAILED.name())));
        long refundedToday = count(paymentRefundOrderMapper.selectCount(new LambdaQueryWrapper<PaymentRefundOrder>()
                .eq(PaymentRefundOrder::getStatus, RefundOrderStatus.REFUNDED.name())
                .ge(PaymentRefundOrder::getUpdatedAt, start)
                .le(PaymentRefundOrder::getUpdatedAt, end)));
        return new PaymentOpsSnapshot.RefundStats(processing, failed, refundedToday);
    }

    /**
     * 回调接收与处理结果。
     *
     * @param start 当日开始
     * @param end   当日结束
     * @return 回调统计
     */
    private PaymentOpsSnapshot.NotifyStats notifyStats(LocalDateTime start, LocalDateTime end) {
        long receivedToday = count(paymentNotifyLogMapper.selectCount(new LambdaQueryWrapper<PaymentNotifyLog>()
                .ge(PaymentNotifyLog::getReceivedTime, start)
                .le(PaymentNotifyLog::getReceivedTime, end)));
        long succeededToday = count(paymentNotifyLogMapper.selectCount(new LambdaQueryWrapper<PaymentNotifyLog>()
                .eq(PaymentNotifyLog::getProcessStatus, NOTIFY_SUCCESS)
                .ge(PaymentNotifyLog::getReceivedTime, start)
                .le(PaymentNotifyLog::getReceivedTime, end)));
        long failedToday = count(paymentNotifyLogMapper.selectCount(new LambdaQueryWrapper<PaymentNotifyLog>()
                .eq(PaymentNotifyLog::getProcessStatus, NOTIFY_FAILED)
                .ge(PaymentNotifyLog::getReceivedTime, start)
                .le(PaymentNotifyLog::getReceivedTime, end)));
        long inFlight = count(paymentNotifyLogMapper.selectCount(new LambdaQueryWrapper<PaymentNotifyLog>()
                .in(PaymentNotifyLog::getProcessStatus, NOTIFY_IN_FLIGHT)
                .ge(PaymentNotifyLog::getReceivedTime, start)));
        long pendingErrors = count(paymentNotifyErrorMapper.selectCount(new LambdaQueryWrapper<PaymentNotifyError>()
                .isNull(PaymentNotifyError::getResolvedAt)));
        return new PaymentOpsSnapshot.NotifyStats(receivedToday, succeededToday, failedToday, inFlight, pendingErrors);
    }

    /**
     * 商户规模。
     *
     * @return 商户统计
     */
    private PaymentOpsSnapshot.MerchantStats merchantStats() {
        long total = count(merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>()));
        long active = count(merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, 1)));
        List<Object> configuredMerchantIds = merchantChannelMapper.selectObjs(new QueryWrapper<MerchantChannel>()
                .select("distinct pay_merchant_id")
                .isNotNull("pay_merchant_id"));
        return new PaymentOpsSnapshot.MerchantStats(total, active, configuredMerchantIds.size());
    }

    /**
     * 空值安全的计数。
     *
     * @param value 计数值
     * @return 非空计数值
     */
    private static long count(Long value) {
        return value == null ? 0L : value;
    }
}
