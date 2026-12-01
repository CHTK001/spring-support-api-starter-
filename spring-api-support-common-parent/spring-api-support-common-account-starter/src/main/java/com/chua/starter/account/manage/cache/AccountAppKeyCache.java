package com.chua.starter.account.manage.cache;

import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * AppKey 读缓存。
 *
 * <p><b>缓存什么</b>：认证热路径按 {@code appKey} 缓存整行（含 {@code enc:} 密文，解密仍在每次认证时做），
 * 管理面列表按「当前用户 + 关键词」缓存已掩码的行。AppKey 的写操作很少，读操作在外部系统接入后
 * 是每请求一次，回表没有意义。</p>
 *
 * <p><b>一致性</b>：新增 / 更新 / 轮换 / 删除成功后整体失效；多实例下由
 * {@value #TTL_MINUTES} 分钟 TTL 兜底。认证行与列表分开缓存，避免把「已掩码（secret=null）」的行
 * 交给认证路径。</p>
 *
 * <p><b>为什么不缓存 null</b>：未知 appKey 每次回表，避免负缓存把「刚创建」的 key 挡在门外；
 * Caffeine 的 {@code get(key, loader)} 在 loader 返回 null 时不写入缓存。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
public class AccountAppKeyCache {

    /**
     * 缓存名（供诊断 / 指标引用）。
     */
    public static final String NAME = "account-app-key";

    /**
     * 缓存 Bean 名。
     */
    public static final String RESOLVER = "accountAppKeyCache";

    /**
     * 缓存有效期（分钟）：与渠道模型缓存同档，作为跨实例写的兜底。
     */
    public static final int TTL_MINUTES = 5;

    /**
     * 条目上限。
     */
    private static final long MAX_ENTRIES = 4096L;

    /**
     * 认证行缓存：key = appKey，value = 完整行（含密文）。
     */
    private final Cache<String, SysAccountAppKey> byAppKey;

    /**
     * 列表缓存：key = owner + "|" + keyword，value = 已掩码的行。
     */
    private final Cache<String, List<SysAccountAppKey>> lists;

    /**
     * 构造缓存。
     */
    public AccountAppKeyCache() {
        Duration ttl = Duration.ofMinutes(TTL_MINUTES);
        this.byAppKey = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(MAX_ENTRIES).build();
        this.lists = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(MAX_ENTRIES).build();
    }

    /**
     * 按 appKey 取认证行。
     *
     * @param appKey 访问 Key
     * @param loader 未命中时的回表函数
     * @return 认证行；不存在返回 {@code null}
     */
    public SysAccountAppKey get(String appKey, Function<String, SysAccountAppKey> loader) {
        if (appKey == null || appKey.isBlank()) {
            return null;
        }
        return byAppKey.get(appKey, loader);
    }

    /**
     * 取列表快照。
     *
     * @param owner   当前用户（空表示匿名 / 部署级视角）
     * @param keyword 关键词
     * @param loader  未命中时的回表函数
     * @return 已掩码的列表（副本，调用方可安全修改）
     */
    public List<SysAccountAppKey> getList(String owner, String keyword, Supplier<List<SysAccountAppKey>> loader) {
        String key = (owner == null ? "" : owner) + "|" + (keyword == null ? "" : keyword);
        List<SysAccountAppKey> rows = lists.get(key, ignored -> loader.get());
        return rows == null ? new ArrayList<>(0) : new ArrayList<>(rows);
    }

    /**
     * 整体失效：任何写操作成功后调用。
     */
    public void clear() {
        byAppKey.invalidateAll();
        lists.invalidateAll();
    }
}
