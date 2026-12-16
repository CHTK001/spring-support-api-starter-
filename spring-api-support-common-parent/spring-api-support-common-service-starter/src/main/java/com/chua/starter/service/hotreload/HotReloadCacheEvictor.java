package com.chua.starter.service.hotreload;

/**
 * 热重载配置的值缓存清理契约。
 *
 * <p>由 {@link HotReloadConfigService}（Redis / Caffeine 实现）实现；
 * 抽成接口是为了让 {@link HotReloadSettingRefresher} 可以被真实调用验证
 * （热更新最关键是「保存后下一次读取能拿到新值」，缓存清理必须可观测），
 * 不改变任何既有语义——实现方仍是同一个 {@code evict/evictAll}。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public interface HotReloadCacheEvictor {

    /**
     * 清理单个配置编码的缓存。
     *
     * @param code 配置编码
     */
    void evict(String code);

    /**
     * 清理整组缓存。
     */
    void evictAll();
}
