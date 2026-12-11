package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.MerchantWalletLimit;
import com.chua.payment.support.cache.PaymentMerchantCache;
import com.chua.payment.support.entity.WalletAccount;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.MerchantWalletLimitMapper;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.support.service.WalletLimitService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 钱包限额服务实现，校验充值、转账、提现操作是否超出商户设置限额。
 *
 * @author CH
 * @since 4.0.0.50
 */
@Service
@RequiredArgsConstructor
public class WalletLimitServiceImpl implements WalletLimitService {

    /**
     * 限额配置映射器
     */
    private final MerchantWalletLimitMapper limitMapper;
    /**
     * 钱包账户映射器
     */
    private final WalletAccountMapper accountMapper;
    /**
     * 钱包账户日志映射器
     */
    private final WalletAccountLogMapper logMapper;
    /** 限额配置缓存，不包含实际余额与当日累计金额。 */
    private final PaymentMerchantCache merchantCache;
    /** 支付全局配置（商户未配置提现限额时以全局值兜底）。 */
    private final com.chua.payment.support.service.PaymentGlobalConfigService paymentGlobalConfigService;

    @Override
    /**
     * 获取商户钱包限额配置
     * @param merchantId 长整数
     * @return 返回值
    */
    public MerchantWalletLimit getLimit(Long merchantId) {
        if (merchantId == null) {
            return null;
        }
        return merchantCache.read("merchant.wallet-limit", () -> queryLimit(merchantId), merchantId);
    }

    /** 从数据库加载限额，空配置也缓存。 */
    private MerchantWalletLimit queryLimit(Long merchantId) {
        return limitMapper.selectOne(new LambdaQueryWrapper<MerchantWalletLimit>()
                .eq(MerchantWalletLimit::getMerchantId, merchantId)
                .last("limit 1"));
    }

    @Override
    /**
     * 保存或更新限额配置
     * @param limit 参数
     * @return 返回值
    */
    @Transactional(rollbackFor = Exception.class)
    public void saveOrUpdate(MerchantWalletLimit limit) {
        if (limit == null || limit.getMerchantId() == null) {
            throw new PaymentException("限额配置不能为空");
        }
        MerchantWalletLimit existing = queryLimit(limit.getMerchantId());
        if (existing != null) {
            existing.setSingleRechargeLimit(limit.getSingleRechargeLimit());
            existing.setDailyRechargeLimit(limit.getDailyRechargeLimit());
            existing.setSingleWithdrawLimit(limit.getSingleWithdrawLimit());
            existing.setDailyWithdrawLimit(limit.getDailyWithdrawLimit());
            existing.setSingleTransferLimit(limit.getSingleTransferLimit());
            existing.setDailyTransferLimit(limit.getDailyTransferLimit());
            existing.setBalanceLimit(limit.getBalanceLimit());
            limitMapper.updateById(existing);
        } else {
            limitMapper.insert(limit);
        }
        merchantCache.evictAfterCommit();
    }

    @Override
    /**
     * 校验充值限额
     * @param amount 参数
     * @param merchantId 长整数
     * @param userId 长整数
     * @return 返回值
    */
    public void validateRechargeLimit(Long merchantId, Long userId, BigDecimal amount) {
        MerchantWalletLimit limit = getLimit(merchantId);
        if (limit == null) {
            return;
        }

        if (limit.getSingleRechargeLimit() != null && amount.compareTo(limit.getSingleRechargeLimit()) > 0) {
            throw new PaymentException("充值金额超过单笔限额: " + limit.getSingleRechargeLimit());
        }

        if (limit.getDailyRechargeLimit() != null) {
            BigDecimal todayTotal = getTodayAmount(merchantId, userId, "RECHARGE");
            if (todayTotal.add(amount).compareTo(limit.getDailyRechargeLimit()) > 0) {
                throw new PaymentException("充值金额超过每日累计限额: " + limit.getDailyRechargeLimit());
            }
        }
    }

    @Override
    /**
     * 校验提现限额
     * @param amount 参数
     * @param merchantId 长整数
     * @param userId 长整数
     * @return 返回值
    */
    public void validateWithdrawLimit(Long merchantId, Long userId, BigDecimal amount) {
        com.chua.payment.support.vo.WithdrawLimits limits = resolveWithdrawLimits(merchantId);
        BigDecimal singleLimit = limits.singleLimit();
        BigDecimal dailyLimit = limits.dailyLimit();

        if (singleLimit != null && singleLimit.signum() > 0 && amount.compareTo(singleLimit) > 0) {
            throw new PaymentException("提现金额超过单笔限额: " + singleLimit);
        }

        if (dailyLimit != null && dailyLimit.signum() > 0) {
            BigDecimal todayTotal = getTodayAmount(merchantId, userId, "WITHDRAW");
            if (todayTotal.add(amount).compareTo(dailyLimit) > 0) {
                throw new PaymentException("提现金额超过每日累计限额: " + dailyLimit);
            }
        }
    }

    @Override
    /**
     * 解析生效的提现限额（商户优先，未配置回落全局；null/<=0 表示不限制）
     * @param merchantId 长整数
     * @return 返回值
     */
    public com.chua.payment.support.vo.WithdrawLimits resolveWithdrawLimits(Long merchantId) {
        MerchantWalletLimit limit = getLimit(merchantId);
        BigDecimal singleLimit = limit == null ? null : limit.getSingleWithdrawLimit();
        BigDecimal dailyLimit = limit == null ? null : limit.getDailyWithdrawLimit();
        if (singleLimit == null || dailyLimit == null) {
            // 商户未配置提现限额时以全局配置兜底
            com.chua.payment.support.entity.PaymentGlobalConfig global = paymentGlobalConfigService.getConfigEntity();
            if (singleLimit == null) {
                singleLimit = global.getWithdrawSingleLimit();
            }
            if (dailyLimit == null) {
                dailyLimit = global.getWithdrawDailyLimit();
            }
        }
        return new com.chua.payment.support.vo.WithdrawLimits(singleLimit, dailyLimit);
    }

    @Override
    /**
     * 校验转账限额
     * @param amount 参数
     * @param merchantId 长整数
     * @param userId 长整数
     * @return 返回值
    */
    public void validateTransferLimit(Long merchantId, Long userId, BigDecimal amount) {
        MerchantWalletLimit limit = getLimit(merchantId);
        if (limit == null) {
            return;
        }

        if (limit.getSingleTransferLimit() != null && amount.compareTo(limit.getSingleTransferLimit()) > 0) {
            throw new PaymentException("转账金额超过单笔限额: " + limit.getSingleTransferLimit());
        }

        if (limit.getDailyTransferLimit() != null) {
            BigDecimal todayTotal = getTodayAmount(merchantId, userId, "TRANSFER_OUT");
            if (todayTotal.add(amount).compareTo(limit.getDailyTransferLimit()) > 0) {
                throw new PaymentException("转账金额超过每日累计限额: " + limit.getDailyTransferLimit());
            }
        }
    }

    @Override
    /**
     * 校验余额上限
     * @param addAmount 参数
     * @param currentBalance 参数
     * @param merchantId 长整数
     * @param userId 长整数
     * @return 返回值
    */
    public void validateBalanceLimit(Long merchantId, Long userId, BigDecimal currentBalance, BigDecimal addAmount) {
        MerchantWalletLimit limit = getLimit(merchantId);
        if (limit == null || limit.getBalanceLimit() == null) {
            return;
        }

        BigDecimal afterBalance = currentBalance.add(addAmount);
        if (afterBalance.compareTo(limit.getBalanceLimit()) > 0) {
            throw new PaymentException("余额将超过上限: " + limit.getBalanceLimit());
        }
    }

    /**
     * 统计用户当日指定业务类型的累计变动金额
     *
     * @param merchantId 商户标识
     * @param userId 用户标识
     * @param bizType 业务类型
     * @return 当日累计金额
     */
    private BigDecimal getTodayAmount(Long merchantId, Long userId, String bizType) {
        LocalDateTime startOfDay = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
        LocalDateTime endOfDay = LocalDateTime.of(LocalDate.now(), LocalTime.MAX);

        BigDecimal total = sumOfBizType(merchantId, userId, bizType, startOfDay, endOfDay);
        if ("WITHDRAW".equals(bizType)) {
            // 已取消的提现（用户主动取消/审批驳回）不占用当日额度：冻结时记 WITHDRAW，取消时记 WITHDRAW_CANCEL，按差额计算
            total = total.subtract(sumOfBizType(merchantId, userId, "WITHDRAW_CANCEL", startOfDay, endOfDay))
                    .max(BigDecimal.ZERO);
        }
        return total;
    }

    /**
     * 统计指定业务类型在时间窗内的金额合计。
     *
     * @param merchantId 商户标识
     * @param userId     用户标识
     * @param bizType    业务类型
     * @param startOfDay 起始时间
     * @param endOfDay   结束时间
     * @return 金额合计
     */
    private BigDecimal sumOfBizType(Long merchantId, Long userId, String bizType,
                                    LocalDateTime startOfDay, LocalDateTime endOfDay) {
        List<WalletAccountLog> logs = logMapper.selectList(new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getUserId, userId)
                .eq(WalletAccountLog::getBizType, bizType)
                .between(WalletAccountLog::getCreatedAt, startOfDay, endOfDay));
        return logs.stream()
                .map(WalletAccountLog::getChangeAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
