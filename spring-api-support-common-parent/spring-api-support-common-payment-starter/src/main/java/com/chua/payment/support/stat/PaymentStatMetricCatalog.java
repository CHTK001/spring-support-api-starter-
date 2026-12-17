package com.chua.payment.support.stat;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.mapper.CouponMapper;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.PaymentRefundOrderMapper;
import com.chua.payment.support.mapper.ProductMapper;
import com.chua.payment.support.mapper.ProfitSharingOrderMapper;
import com.chua.payment.support.mapper.ReconciliationDiffMapper;
import com.chua.payment.support.mapper.ReconciliationStatementMapper;
import com.chua.payment.support.mapper.TransactionRecordMapper;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.support.mapper.WalletOrderMapper;
import com.chua.payment.support.mapper.WalletWithdrawApprovalMapper;
import com.chua.payment.support.stat.PaymentStatMetric;
import com.chua.payment.support.stat.PaymentStatMetricValue;
import com.chua.payment.support.stat.PaymentStatQuery;
import com.chua.payment.support.stat.PaymentStatSnapshot;
import com.chua.payment.support.stat.PaymentStatTimeRange;
import com.chua.payment.support.stat.PaymentStatWindow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class PaymentStatMetricCatalog {
    public static final String MENU_PAYMENT_ORDERS = "payment-orders";
    public static final String MENU_TRANSACTIONS = "transactions";
    public static final String MENU_REFUNDS = "refunds";
    public static final String MENU_WITHDRAWALS = "withdrawals";
    public static final String MENU_WALLET_LOGS = "wallet-logs";
    public static final String MENU_WALLET_ORDERS = "wallet-orders";
    public static final String MENU_WALLET_ACCOUNTS = "wallet-accounts";
    public static final String MENU_PRODUCTS = "products";
    public static final String MENU_RECONCILIATION = "reconciliation";
    public static final String MENU_COUPONS = "coupons";
    public static final String MENU_PROFIT_SHARING = "profit-sharing";
    public static final String MENU_MERCHANT = "merchant";
    private static final String UNIT_ORDER = "\u7b14";
    private static final String UNIT_AMOUNT = "\u5143";
    private static final String UNIT_CARD = "\u5f20";
    private static final String UNIT_MERCHANT_COUNT = "\u5bb6";
    private static final String UNIT_ITEM = "\u6761";
    private static final List<String> PAID_ORDER_STATUSES = List.of("PAID", "COMPLETED", "REFUNDING", "PARTIALLY_REFUNDED", "REFUNDED", "CLOSED");
    private static final List<String> PENDING_ORDER_STATUSES = List.of("PENDING", "PAYING");
    private static final List<String> CLOSED_ORDER_STATUSES = List.of("CANCELLED", "TIMEOUT", "FAILED", "CLOSED", "MANUALLY_CLOSED");
    private static final Map<String, List<PaymentStatMetric>> CATALOG = PaymentStatMetricCatalog.createCatalog();
    private final PaymentOrderMapper paymentOrderMapper;
    private final PaymentRefundOrderMapper paymentRefundOrderMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final WalletAccountLogMapper walletAccountLogMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletOrderMapper walletOrderMapper;
    private final WalletWithdrawApprovalMapper walletWithdrawApprovalMapper;
    private final ReconciliationStatementMapper reconciliationStatementMapper;
    private final ReconciliationDiffMapper reconciliationDiffMapper;
    private final CouponMapper couponMapper;
    private final ProfitSharingOrderMapper profitSharingOrderMapper;
    private final MerchantMapper merchantMapper;
    private final MerchantChannelMapper merchantChannelMapper;
    private final ProductMapper productMapper;

    public PaymentStatMetricCatalog(PaymentOrderMapper paymentOrderMapper, PaymentRefundOrderMapper paymentRefundOrderMapper, TransactionRecordMapper transactionRecordMapper, WalletAccountLogMapper walletAccountLogMapper, WalletAccountMapper walletAccountMapper, WalletOrderMapper walletOrderMapper, WalletWithdrawApprovalMapper walletWithdrawApprovalMapper, ReconciliationStatementMapper reconciliationStatementMapper, ReconciliationDiffMapper reconciliationDiffMapper, CouponMapper couponMapper, ProfitSharingOrderMapper profitSharingOrderMapper, MerchantMapper merchantMapper, MerchantChannelMapper merchantChannelMapper, ProductMapper productMapper) {
        this.paymentOrderMapper = paymentOrderMapper;
        this.paymentRefundOrderMapper = paymentRefundOrderMapper;
        this.transactionRecordMapper = transactionRecordMapper;
        this.walletAccountLogMapper = walletAccountLogMapper;
        this.walletAccountMapper = walletAccountMapper;
        this.walletOrderMapper = walletOrderMapper;
        this.walletWithdrawApprovalMapper = walletWithdrawApprovalMapper;
        this.reconciliationStatementMapper = reconciliationStatementMapper;
        this.reconciliationDiffMapper = reconciliationDiffMapper;
        this.couponMapper = couponMapper;
        this.profitSharingOrderMapper = profitSharingOrderMapper;
        this.merchantMapper = merchantMapper;
        this.merchantChannelMapper = merchantChannelMapper;
        this.productMapper = productMapper;
    }

    public boolean supports(String menuKey) {
        return CATALOG.containsKey(this.normalize(menuKey));
    }

    public List<PaymentStatMetric> metrics(String menuKey) {
        return CATALOG.getOrDefault(this.normalize(menuKey), List.of());
    }

    public Map<String, List<PaymentStatMetric>> all() {
        LinkedHashMap copy = new LinkedHashMap();
        CATALOG.forEach((menu, metrics) -> copy.put(menu, List.copyOf(metrics)));
        return Collections.unmodifiableMap(copy);
    }

    public PaymentStatSnapshot compute(PaymentStatQuery query) {
        String menuKey = this.normalize(query.menuKey());
        List<PaymentStatMetric> supported = CATALOG.get(menuKey);
        if (supported == null) {
            throw new IllegalArgumentException("\u672a\u5b9a\u4e49\u7684\u7edf\u8ba1\u83dc\u5355: " + query.menuKey());
        }
        Map<String, PaymentStatMetric> index = this.indexOf(supported);
        Set<String> wanted = this.resolveWanted(index, query.metricKeys());
        PaymentStatWindow window = query.window() == null ? PaymentStatWindow.TODAY : query.window();
        List<PaymentStatMetricValue> values = switch (menuKey) {
            case MENU_PAYMENT_ORDERS -> this.paymentOrderMetrics(window, index, wanted);
            case MENU_TRANSACTIONS -> this.transactionMetrics(window, index, wanted);
            case MENU_REFUNDS -> this.refundMetrics(window, index, wanted);
            case MENU_WITHDRAWALS -> this.withdrawalMetrics(window, index, wanted);
            case MENU_WALLET_LOGS -> this.walletLogMetrics(window, index, wanted);
            case MENU_WALLET_ORDERS -> this.walletOrderMetrics(window, index, wanted);
            case MENU_WALLET_ACCOUNTS -> this.walletAccountMetrics(window, index, wanted);
            case MENU_PRODUCTS -> this.productMetrics(index, wanted);
            case MENU_RECONCILIATION -> this.reconciliationMetrics(window, index, wanted);
            case MENU_COUPONS -> this.couponMetrics(window, index, wanted);
            case MENU_PROFIT_SHARING -> this.profitSharingMetrics(window, index, wanted);
            case MENU_MERCHANT -> this.merchantMetrics(window, index, wanted);
            default -> List.of();
        };
        return new PaymentStatSnapshot(menuKey, LocalDateTime.now(), values);
    }

    private List<PaymentStatMetricValue> paymentOrderMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_order_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_order_paid_amount), 0) AS amt", "COALESCE(SUM(pay_order_refund_amount), 0) AS extra"});
        this.applyWindow(wrapper, "pay_order_created_at", window);
        wrapper.eq((Object)"pay_order_deleted", (Object)0);
        wrapper.groupBy((Object)"pay_order_status");
        Map<String, Aggregate> buckets = this.aggregate(this.paymentOrderMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate paid = this.merge(buckets, PAID_ORDER_STATUSES);
        Aggregate pending = this.merge(buckets, PENDING_ORDER_STATUSES);
        Aggregate closed = this.merge(buckets, CLOSED_ORDER_STATUSES);
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("orderTotal", totals.count);
        collector.add("paidCount", paid.count);
        collector.add("paidAmount", paid.amount);
        collector.add("pendingCount", pending.count);
        collector.add("refundedAmount", paid.extra);
        collector.add("closedCount", closed.count);
        return collector.result();
    }

    private List<PaymentStatMetricValue> transactionMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_transaction_record_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_transaction_record_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_transaction_record_created_at", window);
        wrapper.groupBy((Object)"pay_transaction_record_status");
        Map<String, Aggregate> buckets = this.aggregate(this.transactionRecordMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate success = this.merge(buckets, "1");
        Aggregate failed = this.merge(buckets, "0");
        Aggregate processing = this.merge(buckets, "2");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("transactionTotal", totals.count);
        collector.add("successCount", success.count);
        collector.add("failedCount", failed.count);
        collector.add("processingCount", processing.count);
        collector.add("amountTotal", totals.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> refundMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_refund_order_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_refund_order_refund_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_refund_order_created_at", window);
        wrapper.groupBy((Object)"pay_refund_order_status");
        Map<String, Aggregate> buckets = this.aggregate(this.paymentRefundOrderMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate refunded = this.merge(buckets, "REFUNDED");
        Aggregate processing = this.merge(buckets, "PROCESSING");
        Aggregate failed = this.merge(buckets, "FAILED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("refundTotal", totals.count);
        collector.add("refundedCount", refunded.count);
        collector.add("processingCount", processing.count);
        collector.add("failedCount", failed.count);
        collector.add("refundedAmount", refunded.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> withdrawalMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_wallet_withdraw_approval_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_wallet_withdraw_approval_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_wallet_withdraw_approval_created_at", window);
        wrapper.groupBy((Object)"pay_wallet_withdraw_approval_status");
        Map<String, Aggregate> buckets = this.aggregate(this.walletWithdrawApprovalMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate pending = this.merge(buckets, "PENDING");
        Aggregate approved = this.merge(buckets, "APPROVED");
        Aggregate rejected = this.merge(buckets, "REJECTED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("withdrawTotal", totals.count);
        collector.add("pendingCount", pending.count);
        collector.add("approvedCount", approved.count);
        collector.add("rejectedCount", rejected.count);
        collector.add("amountTotal", totals.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> walletLogMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_wallet_account_log_change_type AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_wallet_account_log_change_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_wallet_account_log_created_at", window);
        wrapper.groupBy((Object)"pay_wallet_account_log_change_type");
        Map<String, Aggregate> buckets = this.aggregate(this.walletAccountLogMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate income = this.merge(buckets, "IN");
        Aggregate outcome = this.merge(buckets, "OUT");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("logTotal", totals.count);
        collector.add("incomeCount", income.count);
        collector.add("outcomeCount", outcome.count);
        collector.add("incomeAmount", income.amount);
        collector.add("outcomeAmount", outcome.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> productMetrics(Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.eq((Object)"pay_product_deleted", (Object)0);
        wrapper.select((Object[])new String[]{"pay_product_status AS name", "COUNT(*) AS cnt"});
        wrapper.groupBy((Object)"pay_product_status");
        Map<String, Aggregate> buckets = this.aggregate(this.productMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate enabled = this.merge(buckets, "ENABLED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("productTotal", totals.count);
        collector.add("enabledCount", enabled.count);
        collector.add("disabledCount", totals.count - enabled.count);
        return collector.result();
    }

    private List<PaymentStatMetricValue> walletAccountMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_wallet_account_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_wallet_account_available_balance), 0) AS amt", "COALESCE(SUM(pay_wallet_account_frozen_balance), 0) AS extra"});
        wrapper.groupBy((Object)"pay_wallet_account_status");
        Map<String, Aggregate> buckets = this.aggregate(this.walletAccountMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate normal = this.merge(buckets, "1");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("accountTotal", totals.count);
        collector.add("normalCount", normal.count);
        collector.add("frozenCount", totals.count - normal.count);
        collector.add("balanceTotal", totals.amount);
        collector.add("frozenAmount", totals.extra);
        return collector.result();
    }

    private List<PaymentStatMetricValue> walletOrderMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_wallet_order_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_wallet_order_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_wallet_order_create_time", window);
        wrapper.groupBy((Object)"pay_wallet_order_status");
        Map<String, Aggregate> buckets = this.aggregate(this.walletOrderMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate success = this.merge(buckets, "SUCCESS");
        Aggregate processing = this.merge(buckets, "PENDING", "PROCESSING");
        Aggregate failed = this.merge(buckets, "FAILED", "CANCELLED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("orderTotal", totals.count);
        collector.add("successCount", success.count);
        collector.add("processingCount", processing.count);
        collector.add("failedCount", failed.count);
        collector.add("amountTotal", totals.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> reconciliationMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper statementWrapper = new QueryWrapper();
        statementWrapper.select((Object[])new String[]{"pay_reconciliation_statement_status AS name", "COUNT(*) AS cnt"});
        this.applyWindow(statementWrapper, "pay_reconciliation_statement_created_at", window);
        statementWrapper.groupBy((Object)"pay_reconciliation_statement_status");
        Map<String, Aggregate> buckets = this.aggregate(this.reconciliationStatementMapper, statementWrapper);
        Aggregate totals = this.total(buckets);
        Aggregate matched = this.merge(buckets, "MATCHED");
        Aggregate diff = this.merge(buckets, "DIFF");
        Aggregate failed = this.merge(buckets, "FAILED");
        QueryWrapper diffWrapper = new QueryWrapper();
        diffWrapper.select((Object[])new String[]{"pay_reconciliation_diff_type AS name", "COUNT(*) AS cnt", "COALESCE(SUM(ABS(pay_reconciliation_diff_diff_amount)), 0) AS amt"});
        this.applyWindow(diffWrapper, "pay_reconciliation_diff_created_at", window);
        diffWrapper.groupBy((Object)"pay_reconciliation_diff_type");
        BigDecimal diffAmount = this.total(this.aggregate(this.reconciliationDiffMapper, diffWrapper)).amount;
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("statementTotal", totals.count);
        collector.add("matchedCount", matched.count);
        collector.add("diffCount", diff.count);
        collector.add("failedCount", failed.count);
        collector.add("diffAmount", diffAmount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> couponMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_coupon_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_coupon_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_coupon_created_at", window);
        wrapper.eq((Object)"pay_coupon_deleted", (Object)0);
        wrapper.groupBy((Object)"pay_coupon_status");
        Map<String, Aggregate> buckets = this.aggregate(this.couponMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate unused = this.merge(buckets, "UNUSED");
        Aggregate used = this.merge(buckets, "USED");
        Aggregate expired = this.merge(buckets, "EXPIRED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("couponTotal", totals.count);
        collector.add("unusedCount", unused.count);
        collector.add("usedCount", used.count);
        collector.add("expiredCount", expired.count);
        collector.add("discountAmount", used.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> profitSharingMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_profit_sharing_order_status AS name", "COUNT(*) AS cnt", "COALESCE(SUM(pay_profit_sharing_order_sharing_amount), 0) AS amt"});
        this.applyWindow(wrapper, "pay_profit_sharing_order_created_at", window);
        wrapper.eq((Object)"pay_profit_sharing_order_deleted", (Object)0);
        wrapper.groupBy((Object)"pay_profit_sharing_order_status");
        Map<String, Aggregate> buckets = this.aggregate(this.profitSharingOrderMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate succeeded = this.merge(buckets, "SUCCEEDED");
        Aggregate processing = this.merge(buckets, "PENDING", "PROCESSING");
        Aggregate failed = this.merge(buckets, "FAILED", "RETURNED");
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("sharingTotal", totals.count);
        collector.add("succeededCount", succeeded.count);
        collector.add("processingCount", processing.count);
        collector.add("failedCount", failed.count);
        collector.add("sharingAmount", succeeded.amount);
        return collector.result();
    }

    private List<PaymentStatMetricValue> merchantMetrics(PaymentStatWindow window, Map<String, PaymentStatMetric> index, Set<String> wanted) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"pay_merchant_status AS name", "COUNT(*) AS cnt"});
        this.applyWindow(wrapper, "pay_merchant_created_at", window);
        wrapper.groupBy((Object)"pay_merchant_status");
        Map<String, Aggregate> buckets = this.aggregate(this.merchantMapper, wrapper);
        Aggregate totals = this.total(buckets);
        Aggregate active = this.merge(buckets, "1");
        Aggregate pending = this.merge(buckets, "0");
        Aggregate inactive = this.merge(buckets, "2", "3");
        long configured = this.countConfiguredMerchants(window);
        MetricCollector collector = new MetricCollector(index, wanted);
        collector.add("merchantTotal", totals.count);
        collector.add("activeCount", active.count);
        collector.add("pendingCount", pending.count);
        collector.add("inactiveCount", inactive.count);
        collector.add("configuredCount", configured);
        return collector.result();
    }

    private long countConfiguredMerchants(PaymentStatWindow window) {
        QueryWrapper wrapper = new QueryWrapper();
        wrapper.select((Object[])new String[]{"COUNT(DISTINCT pay_merchant_id) AS cnt"});
        this.applyWindow(wrapper, "pay_merchant_channel_created_at", window);
        List rows = this.merchantChannelMapper.selectMaps((Wrapper)wrapper);
        if (rows == null || rows.isEmpty()) {
            return 0L;
        }
        return this.toLong(((Map)rows.get(0)).get("cnt"));
    }

    private <T> void applyWindow(QueryWrapper<T> wrapper, String column, PaymentStatWindow window) {
        PaymentStatTimeRange range = (window == null ? PaymentStatWindow.TODAY : window).range();
        if (range.start() != null) {
            wrapper.ge(column, range.start());
        }
        if (range.end() != null) {
            wrapper.lt(column, range.end());
        }
    }

    private <T> Map<String, Aggregate> aggregate(BaseMapper<T> mapper, QueryWrapper<T> wrapper) {
        LinkedHashMap<String, Aggregate> buckets = new LinkedHashMap<String, Aggregate>();
        List<Map<String, Object>> rows = mapper.selectMaps(wrapper);
        if (rows == null) {
            return buckets;
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Object nameValue = row.get("name");
            String name = nameValue == null ? "" : String.valueOf(nameValue).toUpperCase(Locale.ROOT);
            Aggregate bucket = buckets.computeIfAbsent(name, key -> new Aggregate());
            bucket.count += this.toLong(row.get("cnt"));
            bucket.amount = bucket.amount.add(this.toDecimal(row.get("amt")));
            bucket.extra = bucket.extra.add(this.toDecimal(row.get("extra")));
        }
        return buckets;
    }

    private Aggregate total(Map<String, Aggregate> buckets) {
        Aggregate merged = new Aggregate();
        for (Aggregate bucket : buckets.values()) {
            merged.count += bucket.count;
            merged.amount = merged.amount.add(bucket.amount);
            merged.extra = merged.extra.add(bucket.extra);
        }
        return merged;
    }

    private Aggregate merge(Map<String, Aggregate> buckets, String ... names) {
        Aggregate merged = new Aggregate();
        for (String name : names) {
            Aggregate bucket = buckets.get(name.toUpperCase(Locale.ROOT));
            if (bucket == null) {
                continue;
            }
            merged.count += bucket.count;
            merged.amount = merged.amount.add(bucket.amount);
            merged.extra = merged.extra.add(bucket.extra);
        }
        return merged;
    }

    private Aggregate merge(Map<String, Aggregate> buckets, List<String> names) {
        Aggregate merged = new Aggregate();
        for (String name : names) {
            Aggregate bucket = buckets.get(name.toUpperCase(Locale.ROOT));
            if (bucket == null) {
                continue;
            }
            merged.count += bucket.count;
            merged.amount = merged.amount.add(bucket.amount);
            merged.extra = merged.extra.add(bucket.extra);
        }
        return merged;
    }

    private Map<String, PaymentStatMetric> indexOf(List<PaymentStatMetric> metrics) {
        LinkedHashMap<String, PaymentStatMetric> index = new LinkedHashMap<String, PaymentStatMetric>();
        for (PaymentStatMetric metric : metrics) {
            index.put(metric.key(), metric);
        }
        return index;
    }

    private Set<String> resolveWanted(Map<String, PaymentStatMetric> index, List<String> wanted) {
        if (wanted == null || wanted.isEmpty()) {
            return new LinkedHashSet<String>(index.keySet());
        }
        LinkedHashSet<String> resolved = new LinkedHashSet<String>();
        for (String key : index.keySet()) {
            if (!wanted.contains(key)) {
                continue;
            }
            resolved.add(key);
        }
        return resolved;
    }

    private String normalize(String menuKey) {
        return menuKey == null ? "" : menuKey.trim();
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            Number number = (Number)value;
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        }
        catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            BigDecimal decimal = (BigDecimal)value;
            return decimal;
        }
        if (value instanceof Number) {
            Number number = (Number)value;
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(value.toString().trim());
        }
        catch (NumberFormatException ignored) {
            return BigDecimal.ZERO;
        }
    }

    private static Map<String, List<PaymentStatMetric>> createCatalog() {
        LinkedHashMap<String, List<PaymentStatMetric>> catalog = new LinkedHashMap<String, List<PaymentStatMetric>>();
        catalog.put(MENU_PAYMENT_ORDERS, List.of(new PaymentStatMetric("orderTotal", "\u8ba2\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("paidCount", "\u5df2\u652f\u4ed8\u8ba2\u5355", UNIT_ORDER, "success"), new PaymentStatMetric("paidAmount", "\u5b9e\u4ed8\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "success"), new PaymentStatMetric("pendingCount", "\u5f85\u652f\u4ed8\u8ba2\u5355", UNIT_ORDER, "warning"), new PaymentStatMetric("refundedAmount", "\u5df2\u9000\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "warning"), new PaymentStatMetric("closedCount", "\u5df2\u5173\u95ed\u8ba2\u5355", UNIT_ORDER, "danger")));
        catalog.put(MENU_TRANSACTIONS, List.of(new PaymentStatMetric("transactionTotal", "\u6d41\u6c34\u603b\u6570", UNIT_ITEM, "neutral"), new PaymentStatMetric("successCount", "\u6210\u529f\u6d41\u6c34", UNIT_ITEM, "success"), new PaymentStatMetric("failedCount", "\u5931\u8d25\u6d41\u6c34", UNIT_ITEM, "danger"), new PaymentStatMetric("processingCount", "\u5904\u7406\u4e2d\u6d41\u6c34", UNIT_ITEM, "warning"), new PaymentStatMetric("amountTotal", "\u4ea4\u6613\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "neutral")));
        catalog.put(MENU_REFUNDS, List.of(new PaymentStatMetric("refundTotal", "\u9000\u6b3e\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("refundedCount", "\u9000\u6b3e\u6210\u529f", UNIT_ORDER, "success"), new PaymentStatMetric("processingCount", "\u9000\u6b3e\u4e2d", UNIT_ORDER, "warning"), new PaymentStatMetric("failedCount", "\u9000\u6b3e\u5931\u8d25", UNIT_ORDER, "danger"), new PaymentStatMetric("refundedAmount", "\u9000\u6b3e\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "success")));
        catalog.put(MENU_WITHDRAWALS, List.of(new PaymentStatMetric("withdrawTotal", "\u63d0\u73b0\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("pendingCount", "\u5f85\u5ba1\u6279\u63d0\u73b0", UNIT_ORDER, "warning"), new PaymentStatMetric("approvedCount", "\u5df2\u901a\u8fc7\u63d0\u73b0", UNIT_ORDER, "success"), new PaymentStatMetric("rejectedCount", "\u5df2\u62d2\u7edd\u63d0\u73b0", UNIT_ORDER, "danger"), new PaymentStatMetric("amountTotal", "\u63d0\u73b0\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "neutral")));
        catalog.put(MENU_WALLET_LOGS, List.of(new PaymentStatMetric("logTotal", "\u6d41\u6c34\u6761\u6570", UNIT_ITEM, "neutral"), new PaymentStatMetric("incomeCount", "\u5165\u8d26\u7b14\u6570", UNIT_ITEM, "success"), new PaymentStatMetric("outcomeCount", "\u51fa\u8d26\u7b14\u6570", UNIT_ITEM, "warning"), new PaymentStatMetric("incomeAmount", "\u5165\u8d26\u91d1\u989d", UNIT_AMOUNT, "success"), new PaymentStatMetric("outcomeAmount", "\u51fa\u8d26\u91d1\u989d", UNIT_AMOUNT, "warning")));
        catalog.put(MENU_WALLET_ORDERS, List.of(new PaymentStatMetric("orderTotal", "\u94b1\u5305\u8ba2\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("successCount", "\u6210\u529f\u8ba2\u5355", UNIT_ORDER, "success"), new PaymentStatMetric("processingCount", "\u5904\u7406\u4e2d\u8ba2\u5355", UNIT_ORDER, "warning"), new PaymentStatMetric("failedCount", "\u5931\u8d25/\u53d6\u6d88\u8ba2\u5355", UNIT_ORDER, "danger"), new PaymentStatMetric("amountTotal", "\u8ba2\u5355\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "neutral")));
        catalog.put(MENU_WALLET_ACCOUNTS, List.of(new PaymentStatMetric("accountTotal", "\u94b1\u5305\u8d26\u6237\u603b\u6570", UNIT_ITEM, "neutral"), new PaymentStatMetric("normalCount", "\u6b63\u5e38\u8d26\u6237", UNIT_ITEM, "success"), new PaymentStatMetric("frozenCount", "\u51bb\u7ed3\u8d26\u6237", UNIT_ITEM, "warning"), new PaymentStatMetric("balanceTotal", "\u53ef\u7528\u4f59\u989d\u5408\u8ba1", UNIT_AMOUNT, "neutral"), new PaymentStatMetric("frozenAmount", "\u63d0\u73b0\u51bb\u7ed3\u5408\u8ba1", UNIT_AMOUNT, "warning")));
        catalog.put(MENU_PRODUCTS, List.of(new PaymentStatMetric("productTotal", "\u5546\u54c1\u603b\u6570", UNIT_ITEM, "neutral"), new PaymentStatMetric("enabledCount", "\u5728\u552e\u5546\u54c1", UNIT_ITEM, "success"), new PaymentStatMetric("disabledCount", "\u505c\u7528\u5546\u54c1", UNIT_ITEM, "warning")));
        catalog.put(MENU_RECONCILIATION, List.of(new PaymentStatMetric("statementTotal", "\u5bf9\u8d26\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("matchedCount", "\u4e00\u81f4\u5bf9\u8d26\u5355", UNIT_ORDER, "success"), new PaymentStatMetric("diffCount", "\u5dee\u5f02\u5bf9\u8d26\u5355", UNIT_ORDER, "warning"), new PaymentStatMetric("failedCount", "\u5931\u8d25\u5bf9\u8d26\u5355", UNIT_ORDER, "danger"), new PaymentStatMetric("diffAmount", "\u5dee\u5f02\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "danger")));
        catalog.put(MENU_COUPONS, List.of(new PaymentStatMetric("couponTotal", "\u4f18\u60e0\u5238\u603b\u6570", UNIT_CARD, "neutral"), new PaymentStatMetric("unusedCount", "\u672a\u4f7f\u7528", UNIT_CARD, "success"), new PaymentStatMetric("usedCount", "\u5df2\u6838\u9500", UNIT_CARD, "neutral"), new PaymentStatMetric("expiredCount", "\u5df2\u8fc7\u671f", UNIT_CARD, "warning"), new PaymentStatMetric("discountAmount", "\u5df2\u6838\u9500\u4f18\u60e0\u91d1\u989d", UNIT_AMOUNT, "neutral")));
        catalog.put(MENU_PROFIT_SHARING, List.of(new PaymentStatMetric("sharingTotal", "\u5206\u8d26\u5355\u603b\u6570", UNIT_ORDER, "neutral"), new PaymentStatMetric("succeededCount", "\u5206\u8d26\u6210\u529f", UNIT_ORDER, "success"), new PaymentStatMetric("processingCount", "\u5904\u7406\u4e2d", UNIT_ORDER, "warning"), new PaymentStatMetric("failedCount", "\u5931\u8d25/\u5df2\u56de\u9000", UNIT_ORDER, "danger"), new PaymentStatMetric("sharingAmount", "\u5206\u8d26\u91d1\u989d\u5408\u8ba1", UNIT_AMOUNT, "success")));
        catalog.put(MENU_MERCHANT, List.of(new PaymentStatMetric("merchantTotal", "\u5546\u6237\u603b\u6570", UNIT_MERCHANT_COUNT, "neutral"), new PaymentStatMetric("activeCount", "\u5df2\u6fc0\u6d3b\u5546\u6237", UNIT_MERCHANT_COUNT, "success"), new PaymentStatMetric("pendingCount", "\u5f85\u5ba1\u6838\u5546\u6237", UNIT_MERCHANT_COUNT, "warning"), new PaymentStatMetric("inactiveCount", "\u505c\u7528/\u6ce8\u9500\u5546\u6237", UNIT_MERCHANT_COUNT, "danger"), new PaymentStatMetric("configuredCount", "\u5df2\u914d\u6e20\u9053\u5546\u6237", UNIT_MERCHANT_COUNT, "neutral")));
        return Collections.unmodifiableMap(catalog);
    }

    private static final class Aggregate {
        private long count;
        private BigDecimal amount = BigDecimal.ZERO;
        private BigDecimal extra = BigDecimal.ZERO;

        private Aggregate() {
        }
    }

    private static final class MetricCollector {
        private final Map<String, PaymentStatMetric> index;
        private final Set<String> wanted;
        private final List<PaymentStatMetricValue> values = new ArrayList<PaymentStatMetricValue>();

        private MetricCollector(Map<String, PaymentStatMetric> index, Set<String> wanted) {
            this.index = index;
            this.wanted = wanted;
        }

        private void add(String key, Number value) {
            if (!this.wanted.contains(key)) {
                return;
            }
            PaymentStatMetric metric = this.index.get(key);
            if (metric == null) {
                return;
            }
            this.values.add(new PaymentStatMetricValue(metric.key(), metric.label(), value, metric.unit(), metric.tone()));
        }

        private List<PaymentStatMetricValue> result() {
            return List.copyOf(this.values);
        }
    }
}

