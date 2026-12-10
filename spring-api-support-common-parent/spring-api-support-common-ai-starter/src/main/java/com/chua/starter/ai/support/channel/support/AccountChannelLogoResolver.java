package com.chua.starter.ai.support.channel.support;

import com.chua.common.support.network.net.NetUtils;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 自定义供应商 Logo 自动解析（按 baseUrl 取站点 favicon）。
 *
 * <p>只在供应商没有显式配置 {@code logo} 时作为兜底：解析失败返回 {@code null}，
 * 由前端回退品牌图标 / 首字母头像，绝不伪造地址。</p>
 *
 * <p>同一 baseUrl 的结果在进程内缓存（含「解析不到」），避免重复探测拖慢保存；
 * 缓存无过期时间，运营改站点图标属于低频场景，重启后自然刷新。</p>
 *
 * @since 4.0.0.52
 * @author CH
 */
public final class AccountChannelLogoResolver {

    /** 单候选探测超时（毫秒）。 */
    private static final int TIMEOUT_MILLIS = 1200;

    /** 缓存：baseUrl → 图标地址；空串表示「已探测但无可用图标」。 */
    private static final ConcurrentHashMap<String, String> CACHE = new ConcurrentHashMap<>();

    private AccountChannelLogoResolver() {
    }

    /**
     * 按基础地址解析可用图标。
     *
     * @param baseUrl 供应商基础地址
     * @return 图标绝对地址；无法解析或探测失败时返回 {@code null}
     */
    public static String resolve(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        String key = baseUrl.trim();
        String cached = CACHE.get(key);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        String resolved;
        try {
            resolved = NetUtils.resolveFaviconUrl(key, TIMEOUT_MILLIS);
        } catch (Exception e) {
            resolved = null;
        }
        CACHE.put(key, resolved == null ? "" : resolved);
        return resolved;
    }
}
