package com.chua.starter.account.manage.cache;

import com.chua.starter.account.manage.store.SysAccountAkSk;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * AK/SK 读缓存：认证行按 AK 缓存，管理面列表按「当前用户 + 关键词」缓存。
 *
 * <p>写操作成功后整体失效；多实例由 {@value #TTL_MINUTES} 分钟 TTL 兜底。
 * 认证行与列表分开缓存，避免把已掩码（sk=null）的行交给验签路径。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
public class AccountAkSkCache {

    /**
     * 缓存名。
     */
    public static final String NAME = "account-ak-sk";

    /**
     * 缓存 Bean 名。
     */
    public static final String RESOLVER = "accountAkSkCache";

    /**
     * 缓存有效期（分钟）。
     */
    public static final int TTL_MINUTES = 5;

    /**
     * 条目上限。
     */
    private static final long MAX_ENTRIES = 4096L;

    /**
     * 认证行缓存。
     */
    private final Cache<String, SysAccountAkSk> byAk;

    /**
     * 列表缓存。
     */
    private final Cache<String, List<SysAccountAkSk>> lists;

    /**
     * 构造缓存。
     */
    public AccountAkSkCache() {
        Duration ttl = Duration.ofMinutes(TTL_MINUTES);
        this.byAk = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(MAX_ENTRIES).build();
        this.lists = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(MAX_ENTRIES).build();
    }

    /**
     * 按 AK 取认证行。
     *
     * @param ak     访问 Key
     * @param loader 回表函数
     * @return 认证行；不存在返回 {@code null}
     */
    public SysAccountAkSk get(String ak, Function<String, SysAccountAkSk> loader) {
        if (ak == null || ak.isBlank()) {
            return null;
        }
        return byAk.get(ak, loader);
    }

    /**
     * 取列表快照。
     *
     * @param owner   当前用户
     * @param keyword 关键词
     * @param loader  回表函数
     * @return 已掩码列表（副本）
     */
    public List<SysAccountAkSk> getList(String owner, String keyword, Supplier<List<SysAccountAkSk>> loader) {
        String key = (owner == null ? "" : owner) + "|" + (keyword == null ? "" : keyword);
        List<SysAccountAkSk> rows = lists.get(key, ignored -> loader.get());
        return rows == null ? new ArrayList<>(0) : new ArrayList<>(rows);
    }

    /**
     * 整体失效。
     */
    public void clear() {
        byAk.invalidateAll();
        lists.invalidateAll();
    }
}
