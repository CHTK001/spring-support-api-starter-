package com.chua.payment.support.lock;

import com.chua.common.support.concurrent.lock.LockFlow;
import com.chua.common.support.concurrent.lock.LockProvider;
import com.chua.payment.support.configuration.PaymentStockProperties;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.wallet.WalletException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 支付域业务锁门面。
 *
 * <p>统一走 utils-common 的 {@link LockProvider} SPI（经 {@link LockFlow} 取实例），
 * 默认 {@code object} 单机锁；通过 {@code plugin.payment.lock.type} 可切换
 * {@code redis} 等已注册实现，业务代码无需改动。锁在事务提交/回滚完成后释放，
 * 避免「锁已放开、事务未提交」的并发窗口。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class PaymentLockSupport {

    /**
     * 库存业务配置（锁类型/等待时间）
     */
    private final PaymentStockProperties properties;

    /**
     * 构造业务锁门面。
     *
     * @param properties 库存业务配置
     */
    public PaymentLockSupport(PaymentStockProperties properties) {
        this.properties = properties;
    }

    /**
     * 返回当前生效的锁类型，供启动日志/诊断使用。
     *
     * @return 锁类型
     */
    public String getLockType() {
        return properties.getLock().getType();
    }

    /**
     * 在业务锁保护下执行任务。
     *
     * @param key    锁名称（同一业务键必须稳定）
     * @param action 待执行任务
     * @param <T>    返回值类型
     * @return 任务结果
     */
    public <T> T execute(String key, Supplier<T> action) {
        String lockType = properties.getLock().getType();
        int waitMillis = properties.getLock().getWaitMillis();
        LockProvider provider = LockFlow.of(key)
                .lockType(lockType)
                .waitTime(waitMillis)
                .provider();
        boolean locked = provider.tryLock(waitMillis, TimeUnit.MILLISECONDS);
        if (!locked) {
            throw new PaymentException("该操作正在处理中，请稍后重试");
        }
        try {
            T result = action.get();
            releaseAfterTransaction(provider);
            return result;
        } catch (RuntimeException ex) {
            releaseAfterTransaction(provider);
            throw translate(ex);
        }
    }

    /**
     * 动账规则在 utils 层抛 {@code WalletException}，必须在进入本模块边界时翻成
     * {@link PaymentException}，否则会以 500 抛给前端（业务错误语义丢失）。
     *
     * @param ex 业务体抛出的异常
     * @return 调用方应看到的异常
     */
    private RuntimeException translate(RuntimeException ex) {
        if (ex instanceof WalletException wallet) {
            return new PaymentException(wallet.getMessage());
        }
        return ex;
    }

    /**
     * 事务内登记「提交/回滚后再解锁」，无事务则立即解锁。
     *
     * @param provider 锁实例
     */
    private void releaseAfterTransaction(LockProvider provider) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    provider.unlock();
                }
            });
            return;
        }
        provider.unlock();
    }
}
