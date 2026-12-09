package com.chua.payment.support.lock;

import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.common.support.task.idempotent.DefaultIdempotentProvider;
import com.chua.common.support.task.idempotent.IdempotentFlow;
import com.chua.common.support.task.idempotent.IdempotentProvider;
import com.chua.payment.support.configuration.PaymentStockProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 支付域幂等门面。
 *
 * <p>基于 utils-common 的 {@link IdempotentFlow} 单例门面；底层统一用
 * {@link DefaultIdempotentProvider}，按配置链式装配 KvEngine（状态）与 LockProvider（锁）：</p>
 * <ul>
 *   <li>{@code kv}：KV CAS 抢占 + TTL 状态；</li>
 *   <li>{@code lock}：LockProvider 真锁 + KV 状态防重放；</li>
 *   <li>{@code memory}：进程内状态。</li>
 * </ul>
 *
 * <p>由 {@code plugin.payment.stock.idempotent.*} 与 {@code plugin.payment.stock.lock.*} 配置切换。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class PaymentIdempotentSupport {

    private final PaymentStockProperties properties;
    private final ObjectProvider<KvEngine> kvEngineProvider;

    /** 按场景缓存的提供者（场景名来自 flow 名称） */
    private final java.util.Map<String, IdempotentProvider> providers = new ConcurrentHashMap<>();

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
     * 按显式场景名执行幂等任务。
     *
     * @param name   幂等场景名（同时决定键前缀）
     * @param key    业务幂等键
     * @param action 待执行任务
     * @param <T>    返回值类型
     * @return 任务结果；重复/处理中返回 null
     */
    public <T> T execute(String name, String key, Supplier<T> action) {
        PaymentStockProperties.Idempotent config = properties.getIdempotent();
        if (!config.isEnabled() || !StringUtils.hasText(key)) {
            return action.get();
        }
        String scene = StringUtils.hasText(name) ? name : config.getKeyPrefix();
        long ttlSeconds = Math.max(1, config.getTtlSeconds());
        IdempotentFlow flow = IdempotentFlow.of(scene)
                .ttl(Duration.ofSeconds(ttlSeconds))
                .provider(provider(scene));
        return flow.execute(key, action);
    }

    /**
     * 按配置链式装配默认提供者。
     *
     * @param scene 场景名
     * @return 提供者
     */
    private IdempotentProvider provider(String scene) {
        return providers.computeIfAbsent(scene, key -> {
            PaymentStockProperties.Idempotent config = properties.getIdempotent();
            String type = StringUtils.hasText(config.getType()) ? config.getType().trim() : "kv";
            DefaultIdempotentProvider provider = DefaultIdempotentProvider.of(key);
            if ("memory".equalsIgnoreCase(type)) {
                return provider;
            }
            KvEngine engine = kvEngineProvider.getIfAvailable();
            if (engine != null) {
                try {
                    engine.containsKey(key + ":probe");
                    provider.kv(engine);
                } catch (RuntimeException exception) {
                    log.warn("[payment] KvEngine 不可用，幂等状态退化为进程内: {}", exception.getMessage());
                }
            }
            if ("lock".equalsIgnoreCase(type)) {
                provider.lock(properties.getLock().getType(), properties.getLock().getWaitMillis());
            }
            return provider;
        });
    }
}
