package com.chua.starter.service.hotreload;

import com.chua.starter.common.support.api.hotupdate.HotUpdateConfigAsset;
import com.chua.starter.common.support.api.hotupdate.HotUpdateRefresher;
import com.chua.starter.common.support.api.hotupdate.HotUpdateState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * {@code hot_reload} 分组（限流额度 / 功能开关等热更新配置）的刷新器。
 *
 * <p>本类把「配置保存后清理 Redis 值缓存」这一步从事件监听器搬进通用
 * {@link com.chua.starter.common.support.api.hotupdate.HotUpdateFlow}：
 * 业务流程只发一次热更新请求（{@code HotUpdateFlow.run}），由门面串起
 * 校验与刷新，刷新器落到 {@link HotReloadConfigService} 的缓存上。
 * 读取侧不变——{@link HotReloadConfigReader} / {@code @HotReloadConfig} 仍按 code
 * 查缓存，缓存被清后下一次调用即读到新值（lazy reload）。</p>
 *
 * <p>资源标识：</p>
 * <ul>
 *   <li>{@code hot_reload} —— 整组刷新（配置被清除/导入时 evictAll）；</li>
 *   <li>{@code hot_reload:<code>} —— 单键刷新（evict 该 code）。</li>
 * </ul>
 *
 * <p>刷新成功只代表「缓存已清、下一次读取取库内真值」；是否需要重启由业务消费者决定，
 * 本刷新器不伪装装配期语义。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HotReloadSettingRefresher implements HotUpdateRefresher {

    /**
     * 资源标识前缀（{@code hot_reload} 或 {@code hot_reload:<code>}）。
     */
    public static final String PREFIX = "hot_reload";

    /**
     * 单键资源前缀。
     */
    public static final String KEY_PREFIX = PREFIX + ":";

    /**
     * 热重载配置缓存服务（唯一的清理入口）。
     */
    private final HotReloadCacheEvictor hotReloadConfigService;

    @Override
    public boolean supports(String assetId) {
        return assetId != null && (PREFIX.equals(assetId) || assetId.startsWith(KEY_PREFIX));
    }

    @Override
    public HotUpdateState refresh(HotUpdateConfigAsset asset) {
        String assetId = asset.assetId();
        if (!assetId.startsWith(KEY_PREFIX)) {
            hotReloadConfigService.evictAll();
            log.info("[hotupdate:hot_reload] 整组缓存已清理 trace={}", asset.traceId());
            return HotUpdateState.done(assetId, asset.traceId());
        }
        String code = assetId.substring(KEY_PREFIX.length()).trim();
        if (code.isEmpty()) {
            hotReloadConfigService.evictAll();
            log.info("[hotupdate:hot_reload] 资源缺少配置编码，按整组处理 trace={}", asset.traceId());
            return HotUpdateState.done(assetId, asset.traceId());
        }
        Map<String, Object> values = asset.values();
        if (Boolean.TRUE.equals(values.get("deleted"))) {
            // 删除：值缓存里可能还有旧值，必须一并清掉（否则「删了还生效」）
            hotReloadConfigService.evict(code);
            log.info("[hotupdate:hot_reload] 已清理已删除配置的缓存 code={} trace={}", code, asset.traceId());
            return HotUpdateState.done(assetId, asset.traceId());
        }
        hotReloadConfigService.evict(code);
        log.info("[hotupdate:hot_reload] 已清理配置缓存 code={} value={} trace={}",
                code, values.get("value"), asset.traceId());
        return HotUpdateState.done(assetId, asset.traceId());
    }
}
