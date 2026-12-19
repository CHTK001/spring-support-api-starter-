package com.chua.starter.ai.support.configuration.adapter;

import com.chua.starter.ai.capability.setting.UserSettingStore;
import com.chua.starter.ai.support.service.SysAiUserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 能力底座用户级设置端口（{@link UserSettingStore}）的业务侧适配器。
 *
 * <p>委托给本模块的 {@link SysAiUserSettingService} 读取用户覆盖值。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
@RequiredArgsConstructor
public class UserSettingStoreAdapter implements UserSettingStore {

    /**
     * 用户级设置业务服务。
     */
    private final SysAiUserSettingService userSettingService;

    @Override
    public Optional<String> getUserValue(String userId, String group, String field) {
        return userSettingService.getUserValue(userId, group, field);
    }
}
