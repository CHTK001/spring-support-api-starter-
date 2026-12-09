package com.chua.payment.support.lock;

import com.chua.common.support.concurrent.lock.LockFlow;
import com.chua.common.support.concurrent.lock.LockProvider;
import com.chua.payment.support.exception.PaymentException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
     * 锁类型，对应 LockProvider SPI 名称；默认单机 object 锁
     */
    @Value("${plugin.payment.lock.type:object}")
    private String lockType;

    /**
     * 获取锁的最长等待时间（毫秒）
     */
    @Value("${plugin.payment.lock.wait-millis:3000}")
    private int waitMillis;

    /**
     * 返回当前生效的锁类型，供启动日志/诊断使用。
     *
     * @return 锁类型
     */
    public String getLockType() {
        return lockType;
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
            throw ex;
        }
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
