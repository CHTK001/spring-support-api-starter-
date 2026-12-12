package com.chua.starter.ai.support.service;

import com.chua.common.support.ai.AiUsage;
import com.chua.starter.ai.support.entity.SysAiAppKey;
import com.chua.starter.ai.support.entity.SysAiPricing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AppKey 计费金额门户测试：供应商成本优先、价目表重算、缓存五折、币种折算与计量准入。
 *
 * <p>纯 JUnit 5，不启动 Spring、不连数据库。被测类 {@link AppKeyBilling} 是
 * 「算钱」与「扣钱」拆开后的算钱门户（{@code AppKeyQuotaGateTest} 覆盖准入与守卫，
 * 本类覆盖金额）。</p>
 *
 * @author CH
 */
class AppKeyBillingTest {

    /** 本次探针在报告里使用的用量形状（29 / 78 token）。 */
    private static AiUsage usage(int inputTokens, int outputTokens, Integer cacheTokens,
                                 BigDecimal totalCost, String currency) {
        AiUsage u = AiUsage.builder()
                .provider("cline")
                .model("cline/cline-free/nemotron-3.5-super-vl")
                .inputTokens(inputTokens)
                .outputTokens(outputTokens)
                .totalTokens(inputTokens + outputTokens)
                .cacheTokens(cacheTokens)
                .totalCost(totalCost)
                .currency(currency)
                .build();
        return u;
    }

    private static SysAiPricing pricing(double inPer1k, double outPer1k, String currency) {
        SysAiPricing p = new SysAiPricing();
        p.setProvider("cline");
        p.setModel("cline/cline-free/nemotron-3.5-super-vl");
        p.setInputPricePer1k(inPer1k);
        p.setOutputPricePer1k(outPer1k);
        p.setCurrency(currency);
        return p;
    }

    private static SysAiAppKey key(String balance, String totalCost, Integer overdraft) {
        SysAiAppKey k = new SysAiAppKey();
        k.setStatus(1);
        k.setDeleted(0);
        k.setBalance(balance == null ? null : new BigDecimal(balance));
        k.setTotalCost(totalCost == null ? null : new BigDecimal(totalCost));
        k.setOverdraftEnabled(overdraft);
        return k;
    }

    @Test
    void chargePrefersProviderTotalCostOverPriceTable() {
        // 用量自带 totalCost 时必须原样采用，不能再按价目表重算（两者会不一致）
        AiUsage u = usage(29, 61, 0, new BigDecimal("0.000023"), "USD");
        AppKeyBilling.Charge charge = AppKeyBilling.chargeOf(u, pricing(0.0015, 0.006, "USD"));
        assertTrue(charge.positive());
        assertEquals(0, new BigDecimal("0.000023").compareTo(charge.amount()));
        assertEquals("USD", charge.currency());
    }

    @Test
    void chargeFallsBackToPriceTableWhenCostMissing() {
        AiUsage u = usage(29, 61, 0, null, "USD");
        AppKeyBilling.Charge charge = AppKeyBilling.chargeOf(u, pricing(0.0015, 0.006, "USD"));
        // 29 × 0.0015 / 1000 + 61 × 0.006 / 1000 = 0.0004095
        assertEquals(0, new BigDecimal("0.0004095").compareTo(charge.amount()));
        assertEquals("USD", charge.currency());
    }

    @Test
    void zeroOrNullTotalCostAlsoFallsBack() {
        AiUsage zero = usage(1000, 0, 0, BigDecimal.ZERO, "USD");
        assertEquals(0, new BigDecimal("0.0015").compareTo(
                AppKeyBilling.chargeOf(zero, pricing(0.0015, 0.006, "USD")).amount()));

        AiUsage nullUsage = usage(1000, 0, 0, null, "USD");
        assertEquals(0, new BigDecimal("0.0015").compareTo(
                AppKeyBilling.chargeOf(nullUsage, pricing(0.0015, 0.006, "USD")).amount()));
    }

    @Test
    void cacheTokensChargedAtHalfInputPrice() {
        // 缓存命中按输入单价五折：1000 输入 + 1000 缓存 = 0.0015 + 0.00075
        AiUsage u = usage(1000, 0, 1000, null, "CNY");
        AppKeyBilling.Charge charge = AppKeyBilling.chargeOf(u, pricing(0.0015, 0.006, "CNY"));
        assertEquals(0, new BigDecimal("0.00225").compareTo(charge.amount()));
    }

    @Test
    void missingPricingOrUsageMeansNoCharge() {
        assertFalse(AppKeyBilling.chargeOf(usage(100, 100, 0, null, "USD"), null).positive());
        assertFalse(AppKeyBilling.chargeOf(null, pricing(0.0015, 0.006, "USD")).positive());
        assertFalse(AppKeyBilling.chargeOf(usage(100, 100, 0, null, "USD"),
                pricing(0.0, 0.0, "USD")).positive(), "双价都为 0 等于无定价，不扣费");
    }

    @Test
    void usageCostMirrorsChargePriority() {
        AiUsage withCost = usage(29, 61, 0, new BigDecimal("0.000023"), "EUR");
        assertEquals(0, new BigDecimal("0.000023").compareTo(AppKeyBilling.usageCost(withCost).amount()));
        assertEquals("EUR", AppKeyBilling.usageCost(withCost).currency());
        assertFalse(AppKeyBilling.usageCost(usage(29, 61, 0, null, "USD")).positive());
        assertFalse(AppKeyBilling.usageCost(null).positive());
    }

    @Test
    void toCnyMultipliesByTheMatchingRateOnly() {
        AppKeyBilling.Charge usd = new AppKeyBilling.Charge(new BigDecimal("0.01"), "USD");
        // 默认汇率 7.1：0.01 × 7.1 = 0.071
        assertEquals(0, new BigDecimal("0.071000").compareTo(
                AppKeyBilling.toCny(usd, new BigDecimal("7.1"), new BigDecimal("7.8"))));
        // 同一金额改成 2.0 时按新汇率：证明配置值真的进了乘法，而不是写死
        assertEquals(0, new BigDecimal("0.020000").compareTo(
                AppKeyBilling.toCny(usd, new BigDecimal("2"), new BigDecimal("7.8"))));

        AppKeyBilling.Charge eur = new AppKeyBilling.Charge(new BigDecimal("0.01"), "eur");
        assertEquals(0, new BigDecimal("0.078000").compareTo(
                AppKeyBilling.toCny(eur, new BigDecimal("7.1"), new BigDecimal("7.8"))));
    }

    @Test
    void toCnyLeavesUnknownOrMissingRateAsFaceValue() {
        BigDecimal usdRate = new BigDecimal("7.1");
        BigDecimal eurRate = new BigDecimal("7.8");
        // 人民币 / 未知币种 / 空币种：不换算
        assertEquals(0, new BigDecimal("0.010000").compareTo(
                AppKeyBilling.toCny(new AppKeyBilling.Charge(new BigDecimal("0.01"), "CNY"), usdRate, eurRate)));
        assertEquals(0, new BigDecimal("0.010000").compareTo(
                AppKeyBilling.toCny(new AppKeyBilling.Charge(new BigDecimal("0.01"), "JPY"), usdRate, eurRate)));
        assertEquals(0, new BigDecimal("0.010000").compareTo(
                AppKeyBilling.toCny(new AppKeyBilling.Charge(new BigDecimal("0.01"), null), usdRate, eurRate)));
        // 汇率缺失或非正数：按原值，不让调用方少收一截还不自知
        AppKeyBilling.Charge usd = new AppKeyBilling.Charge(new BigDecimal("0.01"), "USD");
        assertEquals(0, new BigDecimal("0.010000").compareTo(AppKeyBilling.toCny(usd, null, eurRate)));
        assertEquals(0, new BigDecimal("0.010000").compareTo(
                AppKeyBilling.toCny(usd, BigDecimal.ZERO, eurRate)));
        assertEquals(0, new BigDecimal("0.010000").compareTo(
                AppKeyBilling.toCny(usd, new BigDecimal("-7.1"), eurRate)));
    }

    @Test
    void toCnyRoundsToBalanceScale() {
        // 落库精度 6 位：超出部分按 HALF_UP 收口，避免余额列溢出/对账对不齐
        AppKeyBilling.Charge usd = new AppKeyBilling.Charge(new BigDecimal("0.0000009"), "USD");
        assertEquals(0, new BigDecimal("0.000006").compareTo(
                AppKeyBilling.toCny(usd, new BigDecimal("7.1"), null)));
        assertEquals(BigDecimal.ZERO.compareTo(
                AppKeyBilling.toCny(AppKeyBilling.Charge.ZERO, new BigDecimal("7.1"), null)), 0);
        assertEquals(0, AppKeyBilling.toCny(null, new BigDecimal("7.1"), null).compareTo(BigDecimal.ZERO));
    }

    @Test
    void normalizeFillsScaleForBalanceColumn() {
        assertEquals("5.000000", AppKeyBilling.normalize(new BigDecimal("5")).toPlainString());
        assertEquals("0.000000", AppKeyBilling.normalize(null).toPlainString());
        assertEquals("0.000001", AppKeyBilling.normalize(new BigDecimal("0.0000009")).toPlainString());
    }

    @Test
    void meteredGateMatchesQuotaGateView() {
        // 免计量 = 余额 0 且没花过钱且不透支：这种 Key 的余额恒为 0，
        // 守卫若按余额判会误杀，必须先过这一关（见 AppKeyQuotaGateTest）。
        assertFalse(AppKeyBilling.metered(key("0", "0", 0)));
        assertFalse(AppKeyBilling.metered(key(null, null, null)));
        assertTrue(AppKeyBilling.metered(key("0.000001", "0", 0)));
        assertTrue(AppKeyBilling.metered(key("0", "0.000001", 0)));
        assertTrue(AppKeyBilling.metered(key("0", "0", 1)));
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("0", "0", 0)),
                "免计量 Key 必须放行，否则第一句就被余额误杀");
    }
}
