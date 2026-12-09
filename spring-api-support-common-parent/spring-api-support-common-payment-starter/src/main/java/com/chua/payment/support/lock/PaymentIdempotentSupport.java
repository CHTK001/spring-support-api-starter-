package com.chua.payment.support.lock;

import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.common.support.task.idempotent.IdempotentFlow;
import com.chua.common.support.task.idempotent.IdempotentProvider;
import com.chua.common.support.task.idempotent.KvIdempotentProvider;
import com.chua.common.support.task.idempotent.MemoryIdempotentProvider;
import com.chua.payment.support.configuration.PaymentStockProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 支付域幂等门面。
 *
 * <p>基于 utils-common 新增的 {@link IdempotentFlow} 门户实现，默认复用宿主
 * {@link KvEngine}（Redis/JDBC 等现有能力）做原子抢占与 TTL 记录；
 * 宿主没有可用 KvEngine 或配置为 {@code memory} 时回落进程内实现。
 * 供应者与有效期由 {@code plugin.payment.stock.idempotent.*} 配置。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class PaymentIdempotentSupport {

    /**
     * 库存配置
     */
    private final PaymentStockProperties properties;

    /**
     * 宿主 KV 引擎（可选）
     */
    private final ObjectProvider<KvEngine> kvEngineProvider;

    /**
     * 惰性解析的提供者（进程内缓存，保证 memory 模式跨调用有效）
     */
    private volatile IdempotentProvider provider;

    public PaymentIdempotentSupport(PaymentStockProperties properties, ObjectProvider<KvEngine> kvEngineProvider) {
        this.properties = properties;
        this.kvEngineProvider = kvEngineProvider;
    }

    /**
     * 在幂等保护下执行任务。
     *
     * @param key    业务幂等键（调用方保证同一操作稳定）
     * @param action 待执行任务
     * @param <T>    返回值类型
     * @return 任务结果；重复/处理中返回 null
     */
    public <T> T execute(String key, Supplier<T> action) {
        PaymentStockProperties.Idempotent config = properties.getIdempotent();
        return execute(config.getKeyPrefix(), key, action);
    }

    /**
     * 按显式键前缀执行幂等任务（钱包等业务域与库存共用同一门户，但键空间必须分开）。
     *
     * @param keyPrefix 键前缀
     * @param key       业务幂等键
     * @param action    待执行任务
     * @param <T>       返回值类型
     * @return 任务结果；重复/处理中返回 null
     */
    public <T> T execute(String keyPrefix, String key, Supplier<T> action) {
        PaymentStockProperties.Idempotent config = properties.getIdempotent();
        if (!config.isEnabled() || !StringUtils.hasText(key)) {
            return action.get();
        }
        long ttlSeconds = Math.max(1, config.getTtlSeconds());
        String prefix = StringUtils.hasText(keyPrefix) ? keyPrefix : config.getKeyPrefix();
        IdempotentFlow flow = IdempotentFlow.of(prefix + ":" + key)
                .ttl(Duration.ofSeconds(ttlSeconds))
                .provider(resolveProvider());
        return flow.execute(action);
    }

    /**
     * 解析提供者：优先宿主 KvEngine，不可用时回落内存实现。
     *
     * @return 提供者
     */
    private IdempotentProvider resolveProvider() {
        IdempotentProvider current = provider;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (provider != null) {
                return provider;
            }
            PaymentStockProperties.Idempotent config = properties.getIdempotent();
            IdempotentProvider resolved = null;
            if (!"memory".equalsIgnoreCase(config.getType())) {
                KvEngine engine = kvEngineProvider.getIfAvailable();
                if (engine != null) {
                    try {
                        engine.containsKey(config.getKeyPrefix() + ":probe");
                        resolved = new KvIdempotentProvider(engine);
                    } catch (RuntimeException exception) {
                        log.warn("[payment] KvEngine 不可用，库存幂等退化为进程内实现: {}", exception.getMessage());
                    }
                } else {
                    log.warn("[payment] 未发现 KvEngine Bean，库存幂等使用进程内实现（多实例不共享）");
                }
            }
            provider = resolved == null ? new MemoryIdempotentProvider() : resolved;
            return provider;
        }
    }
}
