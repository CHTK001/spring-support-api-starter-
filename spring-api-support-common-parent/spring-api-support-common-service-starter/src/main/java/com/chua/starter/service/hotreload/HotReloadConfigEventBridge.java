package com.chua.starter.service.hotreload;

import com.chua.starter.common.support.api.hotupdate.HotUpdateFlow;
import com.chua.starter.common.support.api.hotupdate.HotUpdateState;
import com.chua.starter.service.event.HotReloadChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 热重载配置变更事件 → 通用热更新门面的适配器。
 *
 * <p>保存热更新配置（限流额度、功能开关等）并提交事务后，{@code SysSettingServiceImpl}
 * 发布 {@link HotReloadChangedEvent}；本类把它翻译成一次
 * {@link HotUpdateFlow#run(String, Map, String)} 调用，由门面串起
 * 校验与刷新（{@link HotReloadSettingRefresher} 清 {@code sys:hot-reload:config} 缓存），
 * 业务侧不再各自 {@code evict}——「setting 的热重载」只保留
 * {@code HotUpdateFlow} 一条编排线。</p>
 *
 * <p><b>降级</b>：宿主未装配策略中心（{@code plugin.policy.enable=false}）时
 * 容器里没有 {@code HotUpdateFlow}，此时直接清缓存，行为与迁移前一致，
 * 不让热更新因为缺门面而失效。</p>
 *
 * <p>运行时消费者（{@code HotReloadRuntimeConsumer}）仍由
 * {@code HotReloadChangedListener} 按事件分发，本类不改它们的语义。</p>
 *
 * @author CH
 * @since 4.0.0.43
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HotReloadConfigEventBridge {

    /**
     * 热重载配置缓存服务（门面不可用时的降级入口）。
     */
    private final HotReloadCacheEvictor hotReloadConfigService;

    /**
     * 通用热更新门面（可缺失：宿主未装配策略中心）。
     */
    private final ObjectProvider<HotUpdateFlow> hotUpdateFlow;

    /**
     * 配置保存后触发一次热更新（清理值缓存，下一次读取取库内真值）。
     *
     * @param event 热重载事件
     */
    @EventListener
    public void onHotReloadChanged(HotReloadChangedEvent event) {
        String code = event.getCode() == null ? "" : event.getCode().trim();
        HotUpdateFlow flow = hotUpdateFlow.getIfAvailable();
        if (flow == null) {
            // 门面未装配：保持迁移前行为（直接清缓存），不让热更新失效
            if (code.isEmpty()) {
                hotReloadConfigService.evictAll();
            } else {
                hotReloadConfigService.evict(code);
            }
            log.debug("[hot_reload] 未装配 HotUpdateFlow，已直接清理缓存 code={}", code);
            return;
        }
        String assetId = code.isEmpty()
                ? HotReloadSettingRefresher.PREFIX
                : HotReloadSettingRefresher.KEY_PREFIX + code;
        Map<String, Object> values = new LinkedHashMap<>(6);
        values.put("code", code);
        values.put("value", event.getValue());
        values.put("status", event.getStatus());
        HotUpdateState state = flow.run(assetId, values, null);
        if (!state.applied()) {
            // 门面失败不能让运行态停在旧值：兜底清缓存并点名原因
            if (code.isEmpty()) {
                hotReloadConfigService.evictAll();
            } else {
                hotReloadConfigService.evict(code);
            }
            log.warn("[hot_reload] 热更新未生效，已兜底清缓存 code={} phase={} msg={}",
                    code, state.phase(), state.message());
        }
    }
}
