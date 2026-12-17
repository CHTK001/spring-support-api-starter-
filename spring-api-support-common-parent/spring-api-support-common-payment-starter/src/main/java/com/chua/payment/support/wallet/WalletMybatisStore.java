package com.chua.payment.support.wallet;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.chua.payment.support.entity.WalletAccount;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.wallet.WalletAccountSnapshot;
import com.chua.payment.wallet.WalletLogEntry;
import com.chua.payment.wallet.WalletStore;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * {@link WalletStore} 的 MyBatis 实现：余额用条件 UPDATE 原子变更，流水与余额同事务。
 *
 * <p>表结构与 DDL 仍归本模块（`pay_wallet_account` / `pay_wallet_account_log`），
 * 动账规则在 utils 的 {@code WalletLedger}，这里只做持久化与事务边界。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class WalletMybatisStore implements WalletStore {

    private static final int STATUS_ENABLED = WalletAccountSnapshot.STATUS_ENABLED;

    private final WalletAccountMapper walletAccountMapper;

    private final WalletAccountLogMapper walletAccountLogMapper;

    private final TransactionTemplate transactionTemplate;

    /**
     * 构造 MyBatis 存储实现。
     *
     * @param walletAccountMapper    账户映射器
     * @param walletAccountLogMapper 流水映射器
     * @param transactionManager     事务管理器
     */
    public WalletMybatisStore(WalletAccountMapper walletAccountMapper,
                              WalletAccountLogMapper walletAccountLogMapper,
                              PlatformTransactionManager transactionManager) {
        this.walletAccountMapper = walletAccountMapper;
        this.walletAccountLogMapper = walletAccountLogMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<WalletAccountSnapshot> find(long merchantId, long userId) {
        return Optional.ofNullable(select(merchantId, userId)).map(WalletMybatisStore::snapshot);
    }

    @Override
    public WalletAccountSnapshot requireOrCreate(long merchantId, long userId) {
        WalletAccount existing = select(merchantId, userId);
        if (existing != null) {
            return snapshot(existing);
        }
        WalletAccount created = new WalletAccount();
        created.setMerchantId(merchantId);
        created.setUserId(userId);
        created.setAvailableBalance(zero());
        created.setFrozenBalance(zero());
        created.setStatus(STATUS_ENABLED);
        try {
            walletAccountMapper.insert(created);
        } catch (DataIntegrityViolationException duplicate) {
            // 并发开户：唯一键兜底，重新读取即可。
            WalletAccount concurrent = select(merchantId, userId);
            if (concurrent == null) {
                throw duplicate;
            }
            return snapshot(concurrent);
        }
        return snapshot(walletAccountMapper.selectById(created.getId()));
    }

    @Override
    public Optional<WalletAccountSnapshot> addAvailable(long merchantId, long userId, BigDecimal delta) {
        BigDecimal change = WalletAccountSnapshot.scale(delta);
        if (change.signum() == 0) {
            return find(merchantId, userId);
        }
        LambdaUpdateWrapper<WalletAccount> update = baseUpdate(merchantId, userId);
        if (change.signum() > 0) {
            update.setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance + "
                    + change.toPlainString());
        } else {
            BigDecimal abs = change.abs();
            update.setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance - "
                            + abs.toPlainString())
                    .ge(WalletAccount::getAvailableBalance, abs);
        }
        return applyAndRead(update, merchantId, userId);
    }

    @Override
    public Optional<WalletAccountSnapshot> moveAvailableToFrozen(long merchantId, long userId, BigDecimal amount) {
        BigDecimal change = WalletAccountSnapshot.scale(amount);
        LambdaUpdateWrapper<WalletAccount> update = baseUpdate(merchantId, userId)
                .ge(WalletAccount::getAvailableBalance, change)
                .setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance - "
                        + change.toPlainString())
                .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance + "
                        + change.toPlainString());
        return applyAndRead(update, merchantId, userId);
    }

    @Override
    public Optional<WalletAccountSnapshot> moveFrozenToAvailable(long merchantId, long userId, BigDecimal amount) {
        BigDecimal change = WalletAccountSnapshot.scale(amount);
        LambdaUpdateWrapper<WalletAccount> update = baseUpdate(merchantId, userId)
                .ge(WalletAccount::getFrozenBalance, change)
                .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance - "
                        + change.toPlainString())
                .setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance + "
                        + change.toPlainString());
        return applyAndRead(update, merchantId, userId);
    }

    @Override
    public Optional<WalletAccountSnapshot> deductFrozen(long merchantId, long userId, BigDecimal amount) {
        BigDecimal change = WalletAccountSnapshot.scale(amount);
        LambdaUpdateWrapper<WalletAccount> update = baseUpdate(merchantId, userId)
                .ge(WalletAccount::getFrozenBalance, change)
                .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance - "
                        + change.toPlainString());
        return applyAndRead(update, merchantId, userId);
    }

    @Override
    public boolean hasLog(long merchantId, long userId, String bizType, String bizNo) {
        Long count = walletAccountLogMapper.selectCount(new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getUserId, userId)
                .eq(WalletAccountLog::getBizType, bizType)
                .eq(WalletAccountLog::getBizNo, bizNo));
        return count != null && count > 0;
    }

    @Override
    public void appendLog(WalletLogEntry entry) {
        WalletAccountLog log = new WalletAccountLog();
        log.setMerchantId(entry.merchantId());
        log.setUserId(entry.userId());
        log.setBizType(entry.bizType());
        log.setBizNo(entry.bizNo());
        log.setChangeType(entry.changeType());
        log.setChangeAmount(entry.changeAmount());
        log.setBalanceBefore(entry.balanceBefore());
        log.setBalanceAfter(entry.balanceAfter());
        log.setOperator(entry.operator());
        log.setRemark(entry.remark());
        walletAccountLogMapper.insert(log);
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }

    /**
     * 以商户 + 用户为条件构造更新包装器（不依赖预先读到的账户主键）。
     *
     * @param merchantId 商户标识
     * @param userId     用户标识
     * @return 更新包装器
     */
    private LambdaUpdateWrapper<WalletAccount> baseUpdate(long merchantId, long userId) {
        return new LambdaUpdateWrapper<WalletAccount>()
                .eq(WalletAccount::getMerchantId, merchantId)
                .eq(WalletAccount::getUserId, userId);
    }

    /**
     * 执行条件更新并回读最新快照。
     *
     * @param update     更新包装器
     * @param merchantId 商户标识
     * @param userId     用户标识
     * @return 变更后快照；条件不满足返回空
     */
    private Optional<WalletAccountSnapshot> applyAndRead(LambdaUpdateWrapper<WalletAccount> update,
                                                         long merchantId, long userId) {
        int updated = walletAccountMapper.update(null, update);
        if (updated <= 0) {
            return Optional.empty();
        }
        return Optional.ofNullable(select(merchantId, userId)).map(WalletMybatisStore::snapshot);
    }

    private WalletAccount select(long merchantId, long userId) {
        return walletAccountMapper.selectOne(new LambdaQueryWrapper<WalletAccount>()
                .eq(WalletAccount::getMerchantId, merchantId)
                .eq(WalletAccount::getUserId, userId)
                .last("limit 1"));
    }

    private static WalletAccountSnapshot snapshot(WalletAccount account) {
        if (account == null) {
            return null;
        }
        return new WalletAccountSnapshot(account.getId(), account.getMerchantId(), account.getUserId(),
                account.getAvailableBalance(), account.getFrozenBalance(),
                account.getStatus() == null ? 0 : account.getStatus(), account.getCreatedAt(),
                account.getUpdatedAt());
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(WalletAccountSnapshot.AMOUNT_SCALE, RoundingMode.HALF_UP);
    }
}
