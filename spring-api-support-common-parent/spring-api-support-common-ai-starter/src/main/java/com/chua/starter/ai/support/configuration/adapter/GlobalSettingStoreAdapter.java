package com.chua.starter.ai.support.configuration.adapter;

import com.chua.starter.ai.capability.setting.GlobalSettingStore;
import com.chua.starter.ai.support.service.SysAiGlobalSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 能力底座全局设置端口（{@link GlobalSettingStore}）的业务侧适配器。
 *
 * <p>把契约调用委托给本模块的 {@link SysAiGlobalSettingService}（落库、缓存与表结构均归 api 业务侧），
 * 能力模块可脱离持久层独立装配。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
@RequiredArgsConstructor
public class GlobalSettingStoreAdapter implements GlobalSettingStore {

    /**
     * 全局设置业务服务。
     */
    private final SysAiGlobalSettingService globalSettingService;

    @Override
    public Optional<String> getValue(String group, String field) {
        return globalSettingService.getValue(group, field);
    }

    @Override
    public Optional<String> getValueDirect(String group, String field) {
        return globalSettingService.getValueDirect(group, field);
    }

    @Override
    public void upsertValue(String group, String field, String value, String description) {
        globalSettingService.upsertValue(group, field, value, description);
    }

    @Override
    public List<Map<String, Object>> list(String group) {
        return globalSettingService.list(group);
    }

    @Override
    public void replace(Object request) {
        globalSettingService.replace(request);
    }

    @Override
    public void upsertField(String group, String field, String value, String valueType, String description, int sort) {
        globalSettingService.upsertField(group, field, value, valueType, description, sort);
    }

    @Override
    public int syncDescriptions(String group, Map<String, String> fieldToDescription) {
        return globalSettingService.syncDescriptions(group, fieldToDescription);
    }
}
