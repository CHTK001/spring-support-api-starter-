package com.chua.starter.ai.support.service;

import com.chua.starter.ai.support.entity.SysAiAppKey;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AppKey 额度闸门门户测试：余额计费守卫的语义（免计量 / 预付 / 透支）。
 *
 * <p>纯 JUnit 5，不启动 Spring、不连数据库。被测类是两个入口（网关与实例端口）
 * 共用的纯函数门户，因此这里断言全部落在「该不该放行」这一业务结论上。</p>
 *
 * @author CH
 */
class AppKeyQuotaGateTest {

    /**
     * 造一把 Key。
     *
     * @param balance    余额
     * @param totalCost  累计费用
     * @param overdraft  是否允许透支（1 允许）
     * @return Key 实体
     */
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
    void nullKeyIsNotBillable() {
        assertEquals(AppKeyQuotaGate.Deny.INSUFFICIENT_BALANCE, AppKeyQuotaGate.checkBillable(null));
    }

    @Test
    void freeKeyWithZeroBalanceIsAllowed() {
        // 余额 0、没花过钱、未开透支 = 免计量 Key，靠次数/Token 配额管控
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("0", "0", 0)));
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key(null, null, null)));
        assertFalse(AppKeyBilling.metered(key("0", "0", 0)), "免计量判定应与守卫口径一致");
    }

    @Test
    void paidKeyWithPositiveBalanceIsAllowed() {
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("5", "0", 0)));
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("0.000001", "0", 0)));
    }

    @Test
    void paidKeyDrainedToZeroIsRejected() {
        // 花过钱（totalCost > 0）说明是预付 Key；余额扣到 0 就是没额度了
        assertEquals(AppKeyQuotaGate.Deny.INSUFFICIENT_BALANCE, AppKeyQuotaGate.checkBillable(key("0", "5", 0)),
                "余额 0 的预付 Key 必须拒绝，旧实现（判 < 0）会放行导致白用一次");
        assertEquals(AppKeyQuotaGate.Deny.INSUFFICIENT_BALANCE, AppKeyQuotaGate.checkBillable(key("0", "0.000029", 0)));
    }

    @Test
    void negativeBalanceRejectedWithoutOverdraft() {
        assertEquals(AppKeyQuotaGate.Deny.INSUFFICIENT_BALANCE, AppKeyQuotaGate.checkBillable(key("-1", "5", 0)));
        assertEquals(AppKeyQuotaGate.Deny.INSUFFICIENT_BALANCE, AppKeyQuotaGate.checkBillable(key("-1", "5", null)));
    }

    @Test
    void overdraftAllowsNegativeAndZeroBalance() {
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("-1", "5", 1)));
        assertEquals(AppKeyQuotaGate.Deny.NONE, AppKeyQuotaGate.checkBillable(key("0", "5", 1)));
    }

    @Test
    void meteredCoversTheThreeQualifyingCases() {
        // 余额 > 0 / 累计费用 > 0 / 已开透支 —— 三者任一即进入预付计量
        assertTrue(AppKeyBilling.metered(key("1", "0", 0)));
        assertTrue(AppKeyBilling.metered(key("0", "1", 0)));
        assertTrue(AppKeyBilling.metered(key("0", "0", 1)));
        assertFalse(AppKeyBilling.metered(null));
    }
}
