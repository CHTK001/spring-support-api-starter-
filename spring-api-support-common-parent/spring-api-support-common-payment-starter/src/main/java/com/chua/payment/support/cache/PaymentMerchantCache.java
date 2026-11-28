package com.chua.payment.support.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.SerializationUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * 商户管理查询的本机快照缓存，不缓存余额、订单、券库存或写操作结果。
 *
 * <p>复用 Caffeine 的有界过期与合并加载；序列化快照隔离可变实体、分页和列表。
 * 事务内读取绕过缓存，写入只在提交后失效。代际键隔离失效前尚未结束的查询，
 * 防止旧查询在清理后重新填入可见缓存。不注册 CacheManager，避免影响宿主装配。
 * 多实例或外部直改由五分钟 TTL 兜底，不承诺跨进程即时一致。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class PaymentMerchantCache {

    /** 仅本模块使用的缓存，空结果以零长度快照保存。 */
    private final Cache<Key, byte[]> snapshots = Caffeine.newBuilder()
            .maximumSize(4096)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    /** 写入提交后的缓存代际。 */
    private final AtomicLong generation = new AtomicLong();

    /**
     * 读取独立快照，加载失败不缓存异常；字节仅来自本进程序列化，不接受外部输入。
     *
     * @param operation 查询类型
     * @param loader 真实查询
     * @param arguments 查询参数（允许 null）
     * @param <T> 查询结果类型，非空结果须可序列化
     * @return 调用方独占的结果
     */
    @SuppressWarnings("unchecked")
    public <T> T read(String operation, Supplier<T> loader, Object... arguments) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return loader.get();
        }
        Key key = new Key(generation.get(), operation,
                Collections.unmodifiableList(new ArrayList<>(Arrays.asList(arguments))));
        byte[] snapshot = snapshots.get(key, ignored -> {
            T value = loader.get();
            return value == null ? new byte[0] : SerializationUtils.serialize(value);
        });
        return snapshot.length == 0 ? null : (T) SerializationUtils.deserialize(snapshot);
    }

    /** 商户相关写操作共用失效边界，包含渠道数量、商户名称与默认回调等关联展示。 */
    public void evictAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidate();
                }
            });
        } else {
            invalidate();
        }
    }

    /** 推进代际后清理旧快照。 */
    private void invalidate() {
        generation.incrementAndGet();
        snapshots.invalidateAll();
    }

    /**
     * 完整查询键，不依赖分隔符拼接或可变 DTO。
     *
     * @param generation 代际
     * @param operation 查询类型
     * @param arguments 参数快照
     */
    private record Key(long generation, String operation, List<Object> arguments) {
    }
}
